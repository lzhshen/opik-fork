package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.pl.SignedOut;
import com.opik.enterprise.identity.pl.UserDeactivated;
import com.opik.enterprise.identity.pl.UserReactivated;
import com.opik.enterprise.workspace.pl.ApiKeyIssued;
import com.opik.enterprise.workspace.pl.ApiKeyRevoked;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import com.opik.enterprise.workspace.pl.CustomRoleDeleted;
import com.opik.enterprise.workspace.pl.CustomRoleRevised;
import com.opik.enterprise.workspace.pl.DataOperationJudged;
import com.opik.enterprise.workspace.pl.DataOperationKind;
import com.opik.enterprise.workspace.pl.KeyAccessDenied;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
import com.opik.enterprise.workspace.pl.ManagerRevoked;
import com.opik.enterprise.workspace.pl.MemberRemoved;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.MembersAdded;
import com.opik.enterprise.workspace.pl.ServiceAccountApproved;
import com.opik.enterprise.workspace.pl.ServiceAccountCreated;
import com.opik.enterprise.workspace.pl.ServiceAccountDeleted;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.ServiceAccountWithdrawn;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import com.opik.enterprise.workspace.pl.WorkspaceRestored;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * How each event reads in the audit trail (rules.md §7, the prototype's {@code audit()} calls): who, what, on what,
 * in which workspace and with which detail. Detail is written in Chinese as the prototype writes it; built-in role
 * names are given their Chinese names, custom role names stay as their creator wrote them (rules.md §8). Workspace,
 * custom role and account operations are platform-wide, so they name no workspace.
 */
public final class AuditEntries {

    /** Whoever a record cannot name: the holder of a key nobody holds. */
    public static final String UNKNOWN_ACTOR = "未知";

    private static final Map<String, String> BUILT_IN_ROLES = Map.of(
            "Manage", "管理", "Write", "读写", "Annotate", "标注", "Read", "只读");
    private static final Map<String, String> PLATFORM_ROLES = Map.of(
            "MEMBER", "普通成员", "PLATFORM_ADMIN", "平台管理员");
    private static final Map<String, String> SIGN_IN_FAILURES = Map.of(
            "REJECTED", "身份源拒绝",
            "TIMED_OUT", "身份源超时",
            "DISABLED", "账号已停用",
            "BAD_CREDENTIALS", "用户名或密码错误",
            "BUILT_IN_ADMIN_DISABLED", "内置管理员账号未启用");
    private static final Map<String, String> KEY_REFUSALS = Map.of(
            "INVALID_KEY", "无效的 Key",
            "DELETED_KEY", "使用了已删除的 Key",
            "NO_WORKSPACE_ACCESS", "无权访问该工作区",
            "WORKSPACE_ARCHIVED", "工作区已归档",
            "MISSING_PERMISSION", "缺少权限");
    private static final String ARROW = " → ";
    private static final String ACTIVE = "正常";
    private static final String DEACTIVATED = "已停用";

    private AuditEntries() {
    }

    public static AuditEntry of(SignedIn event) {
        return success(event.at(), event.account(), event.name(), AuditAction.SIGNED_IN, null, null,
                "方式：" + (event.builtInAdmin() ? "内置管理员账号" : "企业账号"));
    }

    public static AuditEntry of(SignInFailed event) {
        return new AuditEntry(event.at(), event.account(), orUnknown(event.name(), event.account()),
                AuditAction.SIGN_IN_FAILED, null, null, reason(SIGN_IN_FAILURES, event.reason()), null,
                AuditResult.FAILURE);
    }

    /** Under the service account's name, or "未知" for a key nobody ever held; the key itself is never written. */
    public static AuditEntry of(KeyAccessDenied event) {
        return new AuditEntry(event.occurredAt(), event.serviceAccountName(),
                orUnknown(event.serviceAccountName(), null),
                AuditAction.API_KEY_REJECTED, null, event.workspaceName(), reason(KEY_REFUSALS, event.reason()),
                event.sourceIp(), AuditResult.FAILURE);
    }

    /** A deletion Opik asked about: who, in which workspace, at which path; never how many items (Q4). */
    public static AuditEntry of(DataOperationJudged event) {
        return new AuditEntry(event.occurredAt(), event.actorAccount(), event.actorName(), action(event.operation()),
                null, event.workspaceName(), "路径：" + event.path(), event.sourceIp(),
                event.allowed() ? AuditResult.SUCCESS : AuditResult.FAILURE);
    }

    private static AuditAction action(DataOperationKind operation) {
        return switch (operation) {
            case TRACES -> AuditAction.TRACES_DELETED;
            case PROJECT -> AuditAction.PROJECT_DELETED;
            case DASHBOARD -> AuditAction.DASHBOARD_DELETED;
            case GENERATIVE_UI -> AuditAction.GENERATIVE_UI_DELETED;
            case PROMPT -> AuditAction.PROMPT_DELETED;
            case OPTIMIZATION_RUN -> AuditAction.OPTIMIZATION_RUN_DELETED;
            case DATASET -> AuditAction.DATASET_DELETED;
            case ANNOTATION_QUEUE -> AuditAction.ANNOTATION_QUEUE_DELETED;
        };
    }

    public static AuditEntry of(SignedOut event) {
        return success(event.at(), event.account(), event.name(), AuditAction.SIGNED_OUT, null, null, null);
    }

    public static AuditEntry of(PlatformRoleChanged event) {
        return success(event.at(), event.operatorAccount(), event.operatorName(), AuditAction.PLATFORM_ROLE_CHANGED,
                person(event.targetName(), event.targetAccount()), null,
                PLATFORM_ROLES.get(event.previousRole()) + ARROW + PLATFORM_ROLES.get(event.newRole()));
    }

    public static AuditEntry of(UserDeactivated event) {
        return success(event.at(), event.operator(), event.operatorName(), AuditAction.USER_DEACTIVATED,
                person(event.name(), event.account()), null, ACTIVE + ARROW + DEACTIVATED);
    }

    public static AuditEntry of(UserReactivated event) {
        return success(event.at(), event.operator(), event.operatorName(), AuditAction.USER_REACTIVATED,
                person(event.name(), event.account()), null, DEACTIVATED + ARROW + ACTIVE);
    }

    /** One record per person added (the prototype's {@code doAdd}). */
    public static List<AuditEntry> of(MembersAdded event) {
        return event.accounts().stream()
                .map(account -> success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                        AuditAction.MEMBER_ADDED, person(event.names().getOrDefault(account, account), account),
                        event.workspaceName(), "角色：" + role(event.roleName())))
                .toList();
    }

    public static AuditEntry of(MemberRoleChanged event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.MEMBER_ROLE_CHANGED, person(event.memberName(), event.account()), event.workspaceName(),
                role(event.previousRoleName()) + ARROW + role(event.newRoleName()));
    }

    public static AuditEntry of(MemberRemoved event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(), AuditAction.MEMBER_REMOVED,
                person(event.memberName(), event.account()), event.workspaceName(), null);
    }

    public static AuditEntry of(ManagerAssigned event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.MANAGER_ASSIGNED, person(event.managerName(), event.managerAccount()),
                event.workspaceName(), event.previousRoleName() == null
                        ? "新加入"
                        : role(event.previousRoleName()) + ARROW + role("Manage"));
    }

    public static AuditEntry of(ManagerRevoked event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(), AuditAction.MANAGER_REVOKED,
                person(event.managerName(), event.managerAccount()), event.workspaceName(),
                role("Manage") + ARROW + role("Write"));
    }

    public static AuditEntry of(CustomRoleCreated event) {
        return customRole(AuditAction.CUSTOM_ROLE_CREATED, event.occurredAt(), event.operatorAccount(),
                event.operatorName(), event.roleName(), event.baseRoleName());
    }

    public static AuditEntry of(CustomRoleRevised event) {
        return customRole(AuditAction.CUSTOM_ROLE_REVISED, event.occurredAt(), event.operatorAccount(),
                event.operatorName(), event.roleName(), event.baseRoleName());
    }

    public static AuditEntry of(CustomRoleDeleted event) {
        return customRole(AuditAction.CUSTOM_ROLE_DELETED, event.occurredAt(), event.operatorAccount(),
                event.operatorName(), event.roleName(), event.baseRoleName());
    }

    public static AuditEntry of(ServiceAccountRequested event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_REQUESTED, event.serviceAccountName(), event.workspaceName(),
                roleAndPurpose(event.roleName(), event.purpose()));
    }

    public static AuditEntry of(ServiceAccountCreated event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_CREATED, event.serviceAccountName(), event.workspaceName(),
                roleAndPurpose(event.roleName(), event.purpose()));
    }

    public static AuditEntry of(ServiceAccountApproved event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_APPROVED, event.serviceAccountName(), event.workspaceName(),
                event.comment());
    }

    public static AuditEntry of(ServiceAccountRejected event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_REJECTED, event.serviceAccountName(), event.workspaceName(),
                event.comment());
    }

    public static AuditEntry of(ServiceAccountWithdrawn event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_WITHDRAWN, event.serviceAccountName(), event.workspaceName(), null);
    }

    public static AuditEntry of(ServiceAccountDeleted event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.SERVICE_ACCOUNT_DELETED, event.serviceAccountName(), event.workspaceName(), null);
    }

    /** Only which service account got a key: never the key, not even its prefix. */
    public static AuditEntry of(ApiKeyIssued event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(), AuditAction.API_KEY_ISSUED,
                event.serviceAccountName(), event.workspaceName(), null);
    }

    public static AuditEntry of(ApiKeyRevoked event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(), AuditAction.API_KEY_REVOKED,
                event.serviceAccountName(), event.workspaceName(), null);
    }

    public static AuditEntry of(WorkspaceCreated event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.WORKSPACE_CREATED, event.workspaceName(), null,
                event.firstManagerAccount() == null ? null : "首位管理者：" + event.firstManagerName());
    }

    public static AuditEntry of(WorkspaceArchived event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.WORKSPACE_ARCHIVED, event.workspaceName(), null, null);
    }

    public static AuditEntry of(WorkspaceRestored event) {
        return success(event.occurredAt(), event.operatorAccount(), event.operatorName(),
                AuditAction.WORKSPACE_RESTORED, event.workspaceName(), null, null);
    }

    private static AuditEntry customRole(AuditAction action, Instant at, String operatorAccount, String operatorName,
            String roleName, String baseRoleName) {
        return success(at, operatorAccount, operatorName, action, roleName, null, "基于：" + role(baseRoleName));
    }

    private static AuditEntry success(Instant at, String actorAccount, String actorName, AuditAction action,
            String target, String workspaceName, String detail) {
        return new AuditEntry(at, actorAccount, actorName, action, target, workspaceName, detail, null,
                AuditResult.SUCCESS);
    }

    /** "陈静（chen.jing）". */
    private static String person(String name, String account) {
        return (name == null || name.isBlank() ? account : name) + "（" + account + "）";
    }

    private static String role(String roleName) {
        return BUILT_IN_ROLES.getOrDefault(roleName, roleName);
    }

    private static String roleAndPurpose(String roleName, String purpose) {
        return "角色：" + role(roleName) + "；用途：" + purpose;
    }

    private static String reason(Map<String, String> reasons, String code) {
        return "原因：" + reasons.getOrDefault(code, code);
    }

    private static String orUnknown(String name, String account) {
        if (name != null && !name.isBlank()) {
            return name;
        }
        return account == null || account.isBlank() ? UNKNOWN_ACTOR : account;
    }
}
