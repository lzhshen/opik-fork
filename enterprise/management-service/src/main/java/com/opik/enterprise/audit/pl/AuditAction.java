package com.opik.enterprise.audit.pl;

/**
 * Every event rules.md §7 records, each under its category, with its Chinese and English name (as in the prototype's
 * {@code audit()} calls). Data operations are the deletions Opik's callbacks ask about, one per delete permission. Platform settings changes are listed so the log can show
 * and filter them; recording them is US-AUD-03's.
 */
public enum AuditAction {
    SIGNED_IN(AuditCategory.AUTH, "登录成功", "Signed in"),
    SIGN_IN_FAILED(AuditCategory.AUTH, "登录失败", "Sign-in failed"),
    SIGNED_OUT(AuditCategory.AUTH, "退出登录", "Signed out"),
    API_KEY_REJECTED(AuditCategory.AUTH, "API Key 请求被拒绝", "API key request rejected"),

    MEMBER_ADDED(AuditCategory.MEMBER, "添加成员", "Added member"),
    MEMBER_ROLE_CHANGED(AuditCategory.MEMBER, "修改成员角色", "Changed member role"),
    MEMBER_REMOVED(AuditCategory.MEMBER, "移除成员", "Removed member"),
    MANAGER_ASSIGNED(AuditCategory.MEMBER, "指定工作区管理者", "Appointed workspace manager"),
    MANAGER_REVOKED(AuditCategory.MEMBER, "取消工作区管理者身份", "Removed workspace manager"),
    CUSTOM_ROLE_CREATED(AuditCategory.MEMBER, "创建自定义角色", "Created custom role"),
    CUSTOM_ROLE_REVISED(AuditCategory.MEMBER, "修改自定义角色", "Edited custom role"),
    CUSTOM_ROLE_DELETED(AuditCategory.MEMBER, "删除自定义角色", "Deleted custom role"),
    PLATFORM_ROLE_CHANGED(AuditCategory.MEMBER, "修改平台角色", "Changed platform role"),
    USER_DEACTIVATED(AuditCategory.MEMBER, "停用账号", "Deactivated user"),
    USER_REACTIVATED(AuditCategory.MEMBER, "恢复账号", "Reactivated user"),

    SERVICE_ACCOUNT_REQUESTED(AuditCategory.SERVICE_ACCOUNT, "申请服务账号", "Requested service account"),
    SERVICE_ACCOUNT_CREATED(AuditCategory.SERVICE_ACCOUNT, "创建服务账号", "Created service account"),
    SERVICE_ACCOUNT_APPROVED(AuditCategory.SERVICE_ACCOUNT, "通过服务账号申请", "Approved service account"),
    SERVICE_ACCOUNT_REJECTED(AuditCategory.SERVICE_ACCOUNT, "驳回服务账号申请", "Rejected service account"),
    SERVICE_ACCOUNT_WITHDRAWN(AuditCategory.SERVICE_ACCOUNT, "撤回服务账号申请", "Withdrew service account request"),
    SERVICE_ACCOUNT_DELETED(AuditCategory.SERVICE_ACCOUNT, "删除服务账号", "Deleted service account"),
    API_KEY_ISSUED(AuditCategory.SERVICE_ACCOUNT, "新增服务账号 Key", "Added service account key"),
    API_KEY_REVOKED(AuditCategory.SERVICE_ACCOUNT, "删除服务账号 Key", "Deleted service account key"),

    WORKSPACE_CREATED(AuditCategory.WORKSPACE, "创建工作区", "Created workspace"),
    WORKSPACE_ARCHIVED(AuditCategory.WORKSPACE, "归档工作区", "Archived workspace"),
    WORKSPACE_RESTORED(AuditCategory.WORKSPACE, "恢复工作区", "Restored workspace"),

    PLATFORM_SETTINGS_CHANGED(AuditCategory.SETTINGS, "修改平台设置", "Changed platform settings"),

    TRACES_DELETED(AuditCategory.DATA, "删除 trace", "Deleted traces"),
    PROJECT_DELETED(AuditCategory.DATA, "删除项目", "Deleted project"),
    DASHBOARD_DELETED(AuditCategory.DATA, "删除仪表盘", "Deleted dashboard"),
    GENERATIVE_UI_DELETED(AuditCategory.DATA, "删除生成式界面", "Deleted generative UI"),
    PROMPT_DELETED(AuditCategory.DATA, "删除提示词", "Deleted prompt"),
    OPTIMIZATION_RUN_DELETED(AuditCategory.DATA, "删除优化任务", "Deleted optimization run"),
    DATASET_DELETED(AuditCategory.DATA, "删除数据集", "Deleted dataset"),
    ANNOTATION_QUEUE_DELETED(AuditCategory.DATA, "删除标注队列", "Deleted annotation queue");

    private final AuditCategory category;
    private final String zh;
    private final String en;

    AuditAction(AuditCategory category, String zh, String en) {
        this.category = category;
        this.zh = zh;
        this.en = en;
    }

    public AuditCategory category() {
        return category;
    }

    public String zh() {
        return zh;
    }

    public String en() {
        return en;
    }
}
