package com.opik.enterprise.audit.pl;

/** The categories of rules.md §7 an audit record falls under, with their Chinese and English names. */
public enum AuditCategory {
    AUTH("登录认证", "Sign-in"),
    MEMBER("成员与角色", "Members & roles"),
    SERVICE_ACCOUNT("服务账号与 Key", "Service accounts & keys"),
    WORKSPACE("工作区", "Workspaces"),
    SETTINGS("平台设置", "Platform settings"),
    DATA("数据操作", "Data operations");

    private final String zh;
    private final String en;

    AuditCategory(String zh, String en) {
        this.zh = zh;
        this.en = en;
    }

    public String zh() {
        return zh;
    }

    public String en() {
        return en;
    }
}
