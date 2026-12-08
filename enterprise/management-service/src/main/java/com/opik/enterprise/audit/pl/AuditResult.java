package com.opik.enterprise.audit.pl;

/** Whether what was recorded succeeded, with its Chinese and English name. */
public enum AuditResult {
    SUCCESS("成功", "OK"),
    FAILURE("失败", "Failed");

    private final String zh;
    private final String en;

    AuditResult(String zh, String en) {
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
