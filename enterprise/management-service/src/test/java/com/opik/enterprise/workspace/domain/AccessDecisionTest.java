package com.opik.enterprise.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRole;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountStatus;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Rule 1 (roles and permissions) answered by the one access decision, with the fixtures.md people. */
class AccessDecisionTest {

    /** The roles store holding only the four built-in roles. */
    private static final RoleRepository BUILT_IN_ROLES = new RoleRepository() {
        @Override
        public Optional<Role> findById(String roleId) {
            return Role.builtIn(roleId);
        }

        @Override
        public List<Role> findAll() {
            return Role.builtIns();
        }

        @Override
        public boolean existsByName(String name) {
            return Role.builtIns().stream().anyMatch(role -> role.name().equals(name));
        }

        @Override
        public boolean existsByNameExcluding(String name, String roleId) {
            return existsByName(name);
        }

        @Override
        public void add(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }

        @Override
        public void replace(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }

        @Override
        public void remove(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }
    };

    private static final Instant JOINED = Instant.parse("2026-11-03T09:00:00Z");

    private static final Map<String, Workspace> WORKSPACES = Map.of(
            "rd-agent-platform", workspace("rd-agent-platform", WorkspaceStatus.ACTIVE,
                    new Membership("li.na", Role.MANAGE_ID, JOINED),
                    new Membership("wang.lei", Role.WRITE_ID, JOINED),
                    new Membership("liu.yang", Role.READ_ID, JOINED)),
            "cs-chatbot", workspace("cs-chatbot", WorkspaceStatus.ACTIVE,
                    new Membership("li.na", Role.WRITE_ID, JOINED),
                    new Membership("chen.jing", Role.ANNOTATE_ID, JOINED)),
            "risk-llm-eval", workspace("risk-llm-eval", WorkspaceStatus.ACTIVE));

    private final AccessDecision accessDecision = new AccessDecision(BUILT_IN_ROLES);

    @ParameterizedTest(name = "AC-1: {0} in {1} asking for {2} -> {3}")
    @CsvSource({
            "wang.lei,  rd-agent-platform, PROJECT_CREATE,             ALLOWED",
            "liu.yang,  rd-agent-platform, PROJECT_CREATE,             FORBIDDEN",
            "liu.yang,  rd-agent-platform, PROMPT_VIEW,                ALLOWED",
            "liu.yang,  rd-agent-platform, TRACE_SPAN_THREAD_ANNOTATE, FORBIDDEN",
            "chen.jing, cs-chatbot,        TRACE_SPAN_THREAD_ANNOTATE, ALLOWED",
            "chen.jing, cs-chatbot,        PROMPT_VIEW,                FORBIDDEN",
            "li.na,     rd-agent-platform, AI_PROVIDER_UPDATE,         ALLOWED",
            "wang.lei,  rd-agent-platform, AI_PROVIDER_UPDATE,         FORBIDDEN"})
    void signedInMemberIsAllowedOrRefusedByRole(String account, String workspace, Permission permission,
            Decision.Outcome expected) {
        Decision decision = accessDecision.decide(Subject.employee(account),
                Requirement.permissions(Set.of(permission)), Optional.of(WORKSPACES.get(workspace)));

        assertThat(decision.outcome()).isEqualTo(expected);
    }

    @Test
    void endpointDeclaringTwoNamesNeedsBoth() {
        Requirement addTraceToDataset = Requirement.permissions(
                Set.of(Permission.PROJECT_DATA_VIEW, Permission.DATASET_EDIT));

        assertThat(decide(Subject.employee("chen.jing"), addTraceToDataset, "cs-chatbot").outcome())
                .as("AC-2: Annotate has project_data_view but not dataset_edit")
                .isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(Subject.employee("li.na"), addTraceToDataset, "cs-chatbot").outcome())
                .as("Write holds both")
                .isEqualTo(Decision.Outcome.ALLOWED);
    }

    @Test
    void workspaceThePersonIsNotAMemberOfIsRefused() {
        Requirement viewProjects = Requirement.permissions(Set.of(Permission.PROJECT_DATA_VIEW));

        assertThat(decide(Subject.employee("liu.yang"), viewProjects, "cs-chatbot").outcome())
                .as("AC-3: liu.yang is only a member of rd-agent-platform")
                .isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(Subject.employee("liu.yang"), viewProjects, "rd-agent-platform").outcome())
                .isEqualTo(Decision.Outcome.ALLOWED);
    }

    @Test
    void samePersonIsJudgedByTheRoleOfEachWorkspace() {
        Requirement configureAiProvider = Requirement.permissions(Set.of(Permission.AI_PROVIDER_UPDATE));

        assertThat(decide(Subject.employee("li.na"), configureAiProvider, "cs-chatbot").outcome())
                .as("AC-4: li.na is Write in cs-chatbot")
                .isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(Subject.employee("li.na"), configureAiProvider, "rd-agent-platform").outcome())
                .as("li.na is Manage in rd-agent-platform")
                .isEqualTo(Decision.Outcome.ALLOWED);
    }

    @Test
    void platformAdminCountsAsManageInAnyUnarchivedWorkspace() {
        Requirement configureWorkspace = Requirement.permissions(Set.of(Permission.WORKSPACE_SETTINGS_CONFIGURE));

        assertThat(decide(Subject.platformAdmin("zhang.wei"), configureWorkspace, "risk-llm-eval").outcome())
                .as("AC-5: zhang.wei is not a member of risk-llm-eval")
                .isEqualTo(Decision.Outcome.ALLOWED);
        assertThat(decide(Subject.employee("zhao.min"), configureWorkspace, "risk-llm-eval").outcome())
                .as("an employee who is not a member")
                .isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void archivedWorkspaceIsRefusedToEveryone() {
        Workspace archived = workspace("rd-agent-platform", WorkspaceStatus.ARCHIVED,
                new Membership("li.na", Role.MANAGE_ID, JOINED));
        Requirement viewProjects = Requirement.permissions(Set.of(Permission.PROJECT_DATA_VIEW));

        assertThat(accessDecision.decide(Subject.platformAdmin("zhang.wei"), viewProjects, Optional.of(archived))
                .outcome()).isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(accessDecision.decide(Subject.employee("li.na"), viewProjects, Optional.of(archived))
                .outcome()).isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void workspaceThatDoesNotExistIsRefused() {
        Requirement viewProjects = Requirement.permissions(Set.of(Permission.PROJECT_DATA_VIEW));

        assertThat(accessDecision.decide(Subject.platformAdmin("zhang.wei"), viewProjects, Optional.empty())
                .outcome()).isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void unrecognisedRequestIsRefusedEvenToManageAndPlatformAdmin() {
        assertThat(decide(Subject.employee("li.na"), Requirement.unrecognized(), "rd-agent-platform").outcome())
                .as("AC-9/AC-10: Manage member").isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(Subject.platformAdmin("zhang.wei"), Requirement.unrecognized(), "rd-agent-platform")
                .outcome()).as("AC-9/AC-10: platform admin").isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void membershipOnlyRequirementAllowsAnyMemberAndPlatformAdmin() {
        assertThat(decide(Subject.employee("chen.jing"), Requirement.member(), "cs-chatbot").outcome())
                .as("AC-8: Annotate member reads traces").isEqualTo(Decision.Outcome.ALLOWED);
        assertThat(decide(Subject.platformAdmin("zhang.wei"), Requirement.member(), "cs-chatbot").outcome())
                .isEqualTo(Decision.Outcome.ALLOWED);
        assertThat(decide(Subject.employee("liu.yang"), Requirement.member(), "cs-chatbot").outcome())
                .as("not a member").isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @ParameterizedTest(name = "US-WS-01 AC-1: the admin console asked by {0} -> {1}")
    @CsvSource({"nobody, UNAUTHENTICATED", "li.na, FORBIDDEN", "zhang.wei, ALLOWED"})
    void adminConsoleIsOnlyForPlatformAdminsWhateverTheirWorkspaces(String who, Decision.Outcome expected) {
        Subject subject = switch (who) {
            case "nobody" -> Subject.unauthenticated();
            case "zhang.wei" -> Subject.platformAdmin(who);
            default -> Subject.employee(who);
        };

        assertThat(accessDecision.decide(subject, Requirement.platformAdmin(), Optional.empty()).outcome())
                .isEqualTo(expected);
    }

    private static final ServiceAccount CI_REGRESSION_EVAL = ServiceAccount.of("sa-ci", "id-rd-agent-platform",
            "ci-regression-eval", ServiceAccountRole.WRITE, "CI", ServiceAccountStatus.ACTIVE, "li.na", JOINED,
            List.of());
    private static final ServiceAccount SUPPORT_AGENT_PROD = ServiceAccount.of("sa-support", "id-rd-agent-platform",
            "support-agent-prod", ServiceAccountRole.READ, "support", ServiceAccountStatus.ACTIVE, "li.na", JOINED,
            List.of());

    @ParameterizedTest(name = "US-SA-04 AC-1: the key of {0} in {1} asking for {2} -> {3}")
    @CsvSource({
            "ci-regression-eval, rd-agent-platform, EXPERIMENT_CREATE,    ALLOWED",
            "ci-regression-eval, rd-agent-platform, TRACE_SPAN_THREAD_LOG, ALLOWED",
            "support-agent-prod, rd-agent-platform, PROMPT_VIEW,          ALLOWED",
            "support-agent-prod, rd-agent-platform, TRACE_SPAN_THREAD_LOG, FORBIDDEN",
            "support-agent-prod, rd-agent-platform, PROMPT_CREATE,        FORBIDDEN",
            "ci-regression-eval, cs-chatbot,        PROJECT_DATA_VIEW,    FORBIDDEN",
            "ci-regression-eval, rd-agent-platform, AI_PROVIDER_UPDATE,   FORBIDDEN"})
    void serviceAccountKeyIsAllowedOnlyInItsWorkspaceAndByItsRole(String serviceAccount, String workspace,
            Permission permission, Decision.Outcome expected) {
        ServiceAccount holder = serviceAccount.equals("ci-regression-eval") ? CI_REGRESSION_EVAL : SUPPORT_AGENT_PROD;

        assertThat(decide(Subject.serviceAccount(holder), Requirement.permissions(Set.of(permission)), workspace)
                .outcome()).isEqualTo(expected);
    }

    @Test
    void serviceAccountKeyIsNeverAPlatformAdminNorPassesAnUnrecognisedRequest() {
        Subject key = Subject.serviceAccount(CI_REGRESSION_EVAL);

        assertThat(accessDecision.decide(key, Requirement.platformAdmin(), Optional.empty()).outcome())
                .isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(key, Requirement.unrecognized(), "rd-agent-platform").outcome())
                .isEqualTo(Decision.Outcome.FORBIDDEN);
        assertThat(decide(key, Requirement.member(), "rd-agent-platform").outcome())
                .as("a read that names no permission, in its own workspace").isEqualTo(Decision.Outcome.ALLOWED);
        assertThat(decide(key, Requirement.member(), "cs-chatbot").outcome())
                .as("the same read in another workspace").isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void serviceAccountKeyIsRefusedInItsOwnWorkspaceOnceArchived() {
        Workspace archived = workspace("rd-agent-platform", WorkspaceStatus.ARCHIVED);

        assertThat(accessDecision.decide(Subject.serviceAccount(SUPPORT_AGENT_PROD),
                Requirement.permissions(Set.of(Permission.PROMPT_VIEW)), Optional.of(archived)).outcome())
                .isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void usWs04ArchivingClosesTheWorkspaceToMembersPlatformAdminsAndKeysAndRestoringReopensIt() {
        Requirement viewProjects = Requirement.permissions(Set.of(Permission.PROJECT_DATA_VIEW));
        Workspace rd = WORKSPACES.get("rd-agent-platform");
        Workspace archived = rd.archive(2, Instant.parse("2026-12-02T10:00:00Z"));
        Workspace restored = archived.restore();
        List<Subject> everyone = List.of(Subject.employee("li.na"), Subject.employee("liu.yang"),
                Subject.platformAdmin("zhang.wei"), Subject.serviceAccount(SUPPORT_AGENT_PROD));

        everyone.forEach(subject -> {
            assertThat(accessDecision.decide(subject, viewProjects, Optional.of(archived)).outcome())
                    .as("%s once archived", subject.account()).isEqualTo(Decision.Outcome.FORBIDDEN);
            assertThat(accessDecision.decide(subject, viewProjects, Optional.of(restored)).outcome())
                    .as("%s once restored", subject.account()).isEqualTo(Decision.Outcome.ALLOWED);
        });
        assertThat(accessDecision.decide(Subject.employee("li.na"), Requirement.permissions(
                Set.of(Permission.AI_PROVIDER_UPDATE)), Optional.of(restored)).outcome())
                .as("li.na is Manage again").isEqualTo(Decision.Outcome.ALLOWED);
    }

    @ParameterizedTest(name = "US-AUD-04 AC-5/AC-6: {0} reading the activity log of a {1} {2} -> {3}")
    @CsvSource({
            "nobody,      ACTIVE,   rd-agent-platform, UNAUTHENTICATED",
            "li.na,       ACTIVE,   rd-agent-platform, ALLOWED",
            "wang.lei,    ACTIVE,   rd-agent-platform, FORBIDDEN",
            "li.na,       ACTIVE,   cs-chatbot,        FORBIDDEN",
            "zhao.min,    ACTIVE,   risk-llm-eval,     FORBIDDEN",
            "zhang.wei,   ACTIVE,   risk-llm-eval,     ALLOWED",
            "li.na,       ARCHIVED, rd-agent-platform, FORBIDDEN",
            "zhang.wei,   ARCHIVED, rd-agent-platform, ALLOWED",
            "support-key, ACTIVE,   rd-agent-platform, FORBIDDEN"
    })
    void usAud04OnlyTheWorkspacesManagersAndPlatformAdminsReadItsActivityLogAndAdminsStillDoOnceArchived(
            String who, WorkspaceStatus status, String workspaceName, Decision.Outcome expected) {
        Subject subject = switch (who) {
            case "nobody" -> Subject.unauthenticated();
            case "zhang.wei" -> Subject.platformAdmin(who);
            case "support-key" -> Subject.serviceAccount(SUPPORT_AGENT_PROD);
            default -> Subject.employee(who);
        };
        Workspace target = WORKSPACES.get(workspaceName);
        Workspace workspace = status == WorkspaceStatus.ARCHIVED
                ? target.archive(2, Instant.parse("2026-12-02T10:00:00Z"))
                : target;

        assertThat(accessDecision.decide(subject, Requirement.workspaceManager(), Optional.of(workspace)).outcome())
                .isEqualTo(expected);
    }

    @Test
    void usAud04TheActivityLogOfAWorkspaceThatDoesNotExistIsRefusedEvenToAPlatformAdmin() {
        assertThat(accessDecision.decide(Subject.platformAdmin("zhang.wei"), Requirement.workspaceManager(),
                Optional.empty()).outcome()).isEqualTo(Decision.Outcome.FORBIDDEN);
    }

    @Test
    void serviceAccountActsUnderItsOwnName() {
        assertThat(Subject.serviceAccount(CI_REGRESSION_EVAL).account()).isEqualTo("ci-regression-eval");
        assertThat(Subject.serviceAccount(CI_REGRESSION_EVAL).countsAsManager()).isFalse();
    }

    private Decision decide(Subject subject, Requirement requirement, String workspace) {
        return accessDecision.decide(subject, requirement, Optional.of(WORKSPACES.get(workspace)));
    }

    static Workspace workspace(String name, WorkspaceStatus status, Membership... members) {
        return Workspace.of("id-" + name, WorkspaceName.of(name), status, Instant.EPOCH, List.of(members));
    }
}
