package com.opik.enterprise.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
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

    private final AccessDecision accessDecision = new AccessDecision(Role::builtIn);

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

    private Decision decide(Subject subject, Requirement requirement, String workspace) {
        return accessDecision.decide(subject, requirement, Optional.of(WORKSPACES.get(workspace)));
    }

    static Workspace workspace(String name, WorkspaceStatus status, Membership... members) {
        return Workspace.of("id-" + name, WorkspaceName.of(name), status, Instant.EPOCH, List.of(members));
    }
}
