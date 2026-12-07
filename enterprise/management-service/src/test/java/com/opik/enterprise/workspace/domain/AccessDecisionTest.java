package com.opik.enterprise.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Rule 1 (roles and permissions) answered by the one access decision, with the fixtures.md people. */
class AccessDecisionTest {

    private static final Map<String, Workspace> WORKSPACES = Map.of(
            "rd-agent-platform", workspace("rd-agent-platform", WorkspaceStatus.ACTIVE,
                    new Membership("li.na", Role.MANAGE_ID),
                    new Membership("wang.lei", Role.WRITE_ID),
                    new Membership("liu.yang", Role.READ_ID)),
            "cs-chatbot", workspace("cs-chatbot", WorkspaceStatus.ACTIVE,
                    new Membership("li.na", Role.WRITE_ID),
                    new Membership("chen.jing", Role.ANNOTATE_ID)),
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

    static Workspace workspace(String name, WorkspaceStatus status, Membership... members) {
        return Workspace.of("id-" + name, WorkspaceName.of(name), status, List.of(members));
    }
}
