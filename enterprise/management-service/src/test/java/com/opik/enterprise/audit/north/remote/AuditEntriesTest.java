package com.opik.enterprise.audit.north.remote;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.pl.UserDeactivated;
import com.opik.enterprise.identity.pl.UserReactivated;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.pl.ApiKeyIssued;
import com.opik.enterprise.workspace.pl.DataOperationJudged;
import com.opik.enterprise.workspace.pl.DataOperationKind;
import com.opik.enterprise.workspace.pl.KeyAccessDenied;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
import com.opik.enterprise.workspace.pl.ManagerRevoked;
import com.opik.enterprise.workspace.pl.MembersAdded;
import com.opik.enterprise.workspace.pl.ServiceAccountApproved;
import com.opik.enterprise.workspace.pl.ServiceAccountCreated;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * US-AUD-01 (Seam 4): how the details of rules.md §7 read at their edges, without Spring: with or without a first
 * manager or a review comment, newly joined or promoted, every sign-in failure and key refusal, company account or
 * built-in admin. US-AUD-05 (Seam 3): which requests are data operations and how they read.
 */
class AuditEntriesTest {

    private static final Instant AT = Instant.parse("2026-12-02T01:40:02Z");

    @Test
    void theTableOfRule7HasThirtyFiveEventsUnderAllSixOfItsCategories() {
        assertThat(AuditAction.values()).hasSize(35);
        assertThat(Arrays.stream(AuditAction.values()).map(AuditAction::category).distinct())
                .containsExactly(AuditCategory.AUTH, AuditCategory.MEMBER, AuditCategory.SERVICE_ACCOUNT,
                        AuditCategory.WORKSPACE, AuditCategory.SETTINGS, AuditCategory.DATA);
        assertThat(AuditCategory.values()).hasSize(6);
        assertThat(AuditCategory.SERVICE_ACCOUNT.en()).isEqualTo("Service accounts & keys");
        assertThat(AuditAction.API_KEY_REJECTED.en()).isEqualTo("API key request rejected");
    }

    @Test
    void aWorkspaceCreatedWithAFirstManagerNamesThem() {
        AuditEntry entry = AuditEntries.of(new WorkspaceCreated("w1", "risk-llm-eval", "sun.hao", "孙浩", "zhang.wei",
                "张伟", AT));

        assertThat(entry.action()).isEqualTo(AuditAction.WORKSPACE_CREATED);
        assertThat(entry.actorName()).isEqualTo("张伟");
        assertThat(entry.target()).isEqualTo("risk-llm-eval");
        assertThat(entry.workspaceName()).isNull();
        assertThat(entry.detail()).isEqualTo("首位管理者：孙浩");
    }

    @Test
    void aWorkspaceCreatedWithoutAFirstManagerHasNoDetail() {
        assertThat(AuditEntries.of(new WorkspaceCreated("w1", "rd-search-team", null, null, "zhang.wei", "张伟", AT))
                .detail()).isNull();
    }

    @Test
    void aReviewCarriesItsCommentOrNothing() {
        assertThat(AuditEntries.of(approved("用途明确")).detail()).isEqualTo("用途明确");
        assertThat(AuditEntries.of(approved(null)).detail()).isNull();
    }

    @Test
    void aManagerNewlyJoinedOrPromotedFromTheirRole() {
        assertThat(AuditEntries.of(new ManagerAssigned("w1", "rd-agent-platform", "gao.peng", "高鹏", null, null,
                "zhang.wei", "张伟", AT)).detail()).isEqualTo("新加入");
        AuditEntry promoted = AuditEntries.of(new ManagerAssigned("w1", "rd-agent-platform", "wang.lei", "王磊",
                "write", "Write", "zhang.wei", "张伟", AT));
        assertThat(promoted.detail()).isEqualTo("读写 → 管理");
        assertThat(promoted.target()).isEqualTo("王磊（wang.lei）");
        assertThat(promoted.workspaceName()).isEqualTo("rd-agent-platform");
        assertThat(AuditEntries.of(new ManagerRevoked("w1", "rd-agent-platform", "wang.lei", "王磊", "zhang.wei",
                "张伟", AT)).detail()).isEqualTo("管理 → 读写");
    }

    @Test
    void aCustomRoleKeepsItsOwnNameWhenMembersAreAddedWithIt() {
        List<AuditEntry> entries = AuditEntries.of(new MembersAdded("w1", "risk-llm-eval", List.of("lin.yue"),
                Map.of("lin.yue", "林悦"), "c1", "评测员", "sun.hao", "孙浩", AT));

        assertThat(entries).singleElement().satisfies(entry -> {
            assertThat(entry.target()).isEqualTo("林悦（lin.yue）");
            assertThat(entry.detail()).isEqualTo("角色：评测员");
        });
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "REJECTED, 原因：身份源拒绝",
            "TIMED_OUT, 原因：身份源超时",
            "DISABLED, 原因：账号已停用",
            "BAD_CREDENTIALS, 原因：用户名或密码错误",
            "BUILT_IN_ADMIN_DISABLED, 原因：内置管理员账号未启用"})
    void everySignInFailureReadsAsItsReasonAndFails(String reason, String detail) {
        AuditEntry entry = AuditEntries.of(new SignInFailed("wu.qiang", "吴强", reason, AT));

        assertThat(entry.action()).isEqualTo(AuditAction.SIGN_IN_FAILED);
        assertThat(entry.actorName()).isEqualTo("吴强");
        assertThat(entry.detail()).isEqualTo(detail);
        assertThat(entry.result()).isEqualTo(AuditResult.FAILURE);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "INVALID_KEY, 原因：无效的 Key",
            "DELETED_KEY, 原因：使用了已删除的 Key",
            "NO_WORKSPACE_ACCESS, 原因：无权访问该工作区",
            "WORKSPACE_ARCHIVED, 原因：工作区已归档",
            "MISSING_PERMISSION, 原因：缺少权限"})
    void everyKeyRefusalReadsAsItsReasonAndFails(String reason, String detail) {
        AuditEntry entry = AuditEntries.of(new KeyAccessDenied("ci-regression-eval", "rd-agent-platform", reason,
                "172.18.0.7", AT));

        assertThat(entry.action()).isEqualTo(AuditAction.API_KEY_REJECTED);
        assertThat(entry.actorName()).isEqualTo("ci-regression-eval");
        assertThat(entry.workspaceName()).isEqualTo("rd-agent-platform");
        assertThat(entry.sourceIp()).isEqualTo("172.18.0.7");
        assertThat(entry.detail()).isEqualTo(detail);
        assertThat(entry.result()).isEqualTo(AuditResult.FAILURE);
    }

    @Test
    void aKeyNobodyEverHeldIsByUnknown() {
        assertThat(AuditEntries.of(new KeyAccessDenied(null, "rd-agent-platform", "INVALID_KEY", null, AT))
                .actorName()).isEqualTo("未知");
    }

    @Test
    void aSignInFailureThatNamedNobodyIsByUnknown() {
        assertThat(AuditEntries.of(new SignInFailed(null, null, "TIMED_OUT", AT)).actorName()).isEqualTo("未知");
    }

    @Test
    void signingInSaysWhetherWithTheCompanyAccountOrTheBuiltInAdmin() {
        assertThat(AuditEntries.of(new SignedIn("zhao.min", "赵敏", false, AT)).detail()).isEqualTo("方式：企业账号");
        assertThat(AuditEntries.of(new SignedIn("admin", "admin", true, AT)).detail())
                .isEqualTo("方式：内置管理员账号");
    }

    @Test
    void accountChangesReadAsOldToNew() {
        assertThat(AuditEntries.of(new PlatformRoleChanged("zhang.wei", "张伟", "zhou.ting", "周婷", "MEMBER",
                "PLATFORM_ADMIN", AT)).detail()).isEqualTo("普通成员 → 平台管理员");
        assertThat(AuditEntries.of(new PlatformRoleChanged("zhang.wei", "张伟", "zhou.ting", "周婷",
                "PLATFORM_ADMIN", "MEMBER", AT)).detail()).isEqualTo("平台管理员 → 普通成员");
        assertThat(AuditEntries.of(new UserDeactivated("chen.jing", "陈静", "zhang.wei", "张伟", AT)).detail())
                .isEqualTo("正常 → 已停用");
        assertThat(AuditEntries.of(new UserReactivated("chen.jing", "陈静", "zhang.wei", "张伟", AT)).detail())
                .isEqualTo("已停用 → 正常");
    }

    @Test
    void aServiceAccountCreatedByAnAdminReadsLikeAnApplication() {
        assertThat(AuditEntries.of(new ServiceAccountCreated("s1", "search-eval-ci", "w1", "rd-agent-platform",
                "Write", "CI 跑评测", "zhang.wei", "张伟", AT)).detail()).isEqualTo("角色：读写；用途：CI 跑评测");
    }

    @Test
    void aNewKeyNamesTheServiceAccountAndNeverTheKey() {
        AuditEntry entry = AuditEntries.of(new ApiKeyIssued("k1", "opik_sa_c91e", "s1", "ci-regression-eval", "w1",
                "rd-agent-platform", "li.na", "李娜", AT));

        assertThat(entry.target()).isEqualTo("ci-regression-eval");
        assertThat(entry.detail()).isNull();
        assertThat(entry.toString()).doesNotContain("opik_sa_c91e");
    }

    @ParameterizedTest(name = "{0} → {1} / {2}")
    @CsvSource({
            "trace_delete, 删除 trace, Deleted traces",
            "project_delete, 删除项目, Deleted project",
            "dashboard_delete, 删除仪表盘, Deleted dashboard",
            "generative_ui_delete, 删除生成式界面, Deleted generative UI",
            "prompt_delete, 删除提示词, Deleted prompt",
            "optimization_run_delete, 删除优化任务, Deleted optimization run",
            "dataset_delete, 删除数据集, Deleted dataset",
            "annotation_queue_delete, 删除标注队列, Deleted annotation queue"})
    void everyDeletePermissionIsADataOperationWithItsChineseAndEnglishName(String permission, String zh,
            String en) {
        DataOperationKind kind = DataOperationKind.needing(permission).orElseThrow();

        AuditEntry entry = AuditEntries.of(new DataOperationJudged("wang.lei", "王磊", kind, "rd-agent-platform",
                "/v1/private/any", true, "172.18.0.7", AT));

        assertThat(entry.action().category()).isEqualTo(AuditCategory.DATA);
        assertThat(entry.action().zh()).isEqualTo(zh);
        assertThat(entry.action().en()).isEqualTo(en);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Permission.class)
    void onlyDeletePermissionsAreDataOperations(Permission permission) {
        boolean deletes = permission.permissionName().endsWith("_delete");

        assertThat(DataOperationKind.needing(permission.permissionName()).isPresent())
                .as("viewing, exporting, creating and editing are not recorded (Q4)")
                .isEqualTo(deletes);
    }

    @Test
    void anEmployeesDeletionReadsAsWhoInWhichWorkspaceAndThePath() {
        AuditEntry entry = AuditEntries.of(new DataOperationJudged("wang.lei", "王磊", DataOperationKind.TRACES,
                "rd-agent-platform", "/v1/private/traces/delete", true, "172.18.0.7", AT));

        assertThat(entry.occurredAt()).isEqualTo(AT);
        assertThat(entry.actorAccount()).isEqualTo("wang.lei");
        assertThat(entry.actorName()).isEqualTo("王磊");
        assertThat(entry.action()).isEqualTo(AuditAction.TRACES_DELETED);
        assertThat(entry.target()).isNull();
        assertThat(entry.workspaceName()).isEqualTo("rd-agent-platform");
        assertThat(entry.detail()).isEqualTo("路径：/v1/private/traces/delete");
        assertThat(entry.sourceIp()).isEqualTo("172.18.0.7");
        assertThat(entry.result()).isEqualTo(AuditResult.SUCCESS);
    }

    @Test
    void aServiceAccountsDeletionIsUnderItsNameWithNoAccount() {
        AuditEntry entry = AuditEntries.of(new DataOperationJudged(null, "ci-regression-eval",
                DataOperationKind.TRACES, "rd-agent-platform", "/v1/private/traces/delete", true, null, AT));

        assertThat(entry.actorAccount()).isNull();
        assertThat(entry.actorName()).isEqualTo("ci-regression-eval");
    }

    @Test
    void aRefusedDeletionFails() {
        assertThat(AuditEntries.of(new DataOperationJudged("liu.yang", "刘洋", DataOperationKind.TRACES,
                "rd-agent-platform", "/v1/private/traces/delete", false, null, AT)).result())
                .isEqualTo(AuditResult.FAILURE);
    }

    private static ServiceAccountApproved approved(String comment) {
        return new ServiceAccountApproved("s1", "rag-search-prompts", "w1", "rd-agent-platform", "Read", "li.na",
                comment, "zhang.wei", "张伟", AT);
    }
}
