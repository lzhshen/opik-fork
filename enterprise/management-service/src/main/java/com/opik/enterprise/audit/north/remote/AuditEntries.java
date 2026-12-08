package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import java.time.Instant;
import java.util.Map;

/**
 * How each event reads in the audit trail (rules.md §7, the prototype's {@code audit()} calls): who, what, on what,
 * in which workspace and with which detail. Detail is written in Chinese as the prototype writes it; built-in role
 * names are given their Chinese names, custom role names stay as their creator wrote them (rules.md §8).
 */
public final class AuditEntries {

    private static final Map<String, String> BUILT_IN_ROLES = Map.of(
            "Manage", "管理", "Write", "读写", "Annotate", "标注", "Read", "只读");
    private static final String ARROW = " → ";

    private AuditEntries() {
    }

    public static AuditEntry of(MemberRoleChanged event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.MEMBER_ROLE_CHANGED, person(event.memberName(), event.account()), event.workspaceName(),
                role(event.previousRoleName()) + ARROW + role(event.newRoleName()));
    }

    public static AuditEntry of(CustomRoleCreated event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.CUSTOM_ROLE_CREATED, event.roleName(), null, basedOn(event.baseRoleName()));
    }

    public static AuditEntry of(ServiceAccountRequested event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_REQUESTED, event.serviceAccountName(), event.workspaceName(),
                roleAndPurpose(event.roleName(), event.purpose()));
    }

    public static AuditEntry of(ServiceAccountRejected event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_REJECTED, event.serviceAccountName(), event.workspaceName(),
                event.comment());
    }

    public static AuditEntry of(WorkspaceArchived event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.WORKSPACE_ARCHIVED, event.workspaceName(), null, null);
    }

    private static AuditEntry success(Instant at, String actorAccount, String actorName, AuditAction action,
            String target, String workspaceName, String detail) {
        return new AuditEntry(at, actorAccount, actorName, action, target, workspaceName, detail, null,
                AuditResult.SUCCESS);
    }

    /** "陈静（chen.jing）". */
    private static String person(String name, String account) {
        return name + "（" + account + "）";
    }

    private static String role(String roleName) {
        return BUILT_IN_ROLES.getOrDefault(roleName, roleName);
    }

    private static String basedOn(String baseRoleName) {
        return "基于：" + role(baseRoleName);
    }

    private static String roleAndPurpose(String roleName, String purpose) {
        return "角色：" + role(roleName) + "；用途：" + purpose;
    }
}
