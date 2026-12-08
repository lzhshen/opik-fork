package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * US-AUD-01 AC-2: every event rules.md §7 lists, except data operations (US-AUD-05) and platform settings
 * (US-AUD-03), done one after another through the real endpoints, adds a record under the category and with the
 * event name of the table. Real MySQL; only the identity source and the employee directory are the stubs.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class EveryRule7EventAuditTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    AuditScenario scenario;
    String zhangWei;
    String liNa;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        scenario.signIn("zhou.ting", "周婷", "客服部");
        scenario.signIn("chen.jing", "陈静", "客服部");
        scenario.forgetRecords();
    }

    @Test
    void ac2EveryEventOfRule7LeavesARecordUnderItsCategoryAndName() throws Exception {
        expectRecord("登录认证", "登录成功", () -> scenario.signInThroughIdentitySource("sun.hao"));
        expectRecord("登录认证", "登录失败", () -> scenario.signInThroughIdentitySource("wu.qiang"));
        String sunHao = scenario.signIn("sun.hao", "孙浩", "风控部");
        expectRecord("登录认证", "退出登录", () -> scenario.signOut(sunHao));

        expectRecord("成员与角色", "添加成员", () -> scenario.addMembers(liNa, RD, "write", "gao.peng"));
        expectRecord("成员与角色", "修改成员角色", () -> scenario.changeMemberRole(liNa, RD, "gao.peng", "read"));
        expectRecord("成员与角色", "移除成员", () -> scenario.removeMember(liNa, RD, "gao.peng"));
        expectRecord("成员与角色", "指定工作区管理者", () -> scenario.assignManager(zhangWei, RD, "wang.lei"));
        expectRecord("成员与角色", "取消工作区管理者身份", () -> scenario.revokeManager(zhangWei, RD, "wang.lei"));
        MvcResult created = expectRecord("成员与角色", "创建自定义角色",
                () -> scenario.createCustomRole(zhangWei, "外包标注", "annotate"));
        String roleId = scenario.field(created, "id");
        expectRecord("成员与角色", "修改自定义角色",
                () -> scenario.reviseCustomRole(zhangWei, roleId, "外包标注", "read"));
        expectRecord("成员与角色", "删除自定义角色", () -> scenario.deleteCustomRole(zhangWei, roleId));
        expectRecord("成员与角色", "修改平台角色",
                () -> scenario.changePlatformRole(zhangWei, "zhou.ting", "PLATFORM_ADMIN"));
        expectRecord("成员与角色", "停用账号", () -> scenario.deactivate(zhangWei, "chen.jing"));
        expectRecord("成员与角色", "恢复账号", () -> scenario.reactivate(zhangWei, "chen.jing"));

        MvcResult applied = expectRecord("服务账号与 Key", "申请服务账号", () -> scenario.applyServiceAccount(liNa, RD,
                "rag-search-prompts", "read", AuditScenario.RAG_SEARCH_PURPOSE));
        String ragSearch = scenario.field(applied, "id");
        expectRecord("服务账号与 Key", "通过服务账号申请", () -> scenario.approve(zhangWei, ragSearch, "用途明确"));
        String rejected = scenario.serviceAccount(liNa, RD, "search-eval-ci", "write", "评测");
        expectRecord("服务账号与 Key", "驳回服务账号申请", () -> scenario.reject(zhangWei, rejected, "用途不清"));
        String withdrawn = scenario.serviceAccount(liNa, RD, "agent-chat-dev", "read", "调试");
        expectRecord("服务账号与 Key", "撤回服务账号申请", () -> scenario.withdraw(liNa, RD, withdrawn));
        expectRecords(List.of("创建服务账号", "新增服务账号 Key"), () -> scenario.applyServiceAccount(zhangWei, RD,
                "search-eval-ci", "write", "CI 跑评测"));
        MvcResult issued = expectRecord("服务账号与 Key", "新增服务账号 Key",
                () -> scenario.issueKey(liNa, RD, ragSearch));
        String keyId = scenario.field(issued, "id");
        expectRecord("服务账号与 Key", "删除服务账号 Key", () -> scenario.revokeKey(liNa, RD, ragSearch, keyId));
        int before = scenario.records().size();
        scenario.opikKeyCallback(scenario.field(issued, "secret"), RD, "172.18.0.7", "prompt_view");
        assertThat(scenario.awaitRecords(before + 1)).hasSize(before + 1).first().satisfies(record -> {
            assertThat(record.category().zh()).isEqualTo("登录认证");
            assertThat(record.action().zh()).isEqualTo("API Key 请求被拒绝");
        });
        expectRecord("服务账号与 Key", "删除服务账号", () -> scenario.deleteServiceAccount(liNa, RD, ragSearch));

        expectRecord("工作区", "创建工作区", () -> scenario.createWorkspace(zhangWei, "rd-search-team", "sun.hao"));
        expectRecord("工作区", "归档工作区", () -> scenario.archive(zhangWei, "rd-search-team"));
        expectRecord("工作区", "恢复工作区", () -> scenario.restore(zhangWei, "rd-search-team"));
    }

    @Test
    void ac2AddingSeveralPeopleAtOnceLeavesOneRecordForEach() throws Exception {
        scenario.addMembers(liNa, RD, "write", "gao.peng", "xu.li");

        assertThat(scenario.records()).extracting(AuditRecordView::target)
                .containsExactlyInAnyOrder("高鹏（gao.peng）", "徐丽（xu.li）");
        assertThat(scenario.records()).allSatisfy(record -> {
            assertThat(record.action().zh()).isEqualTo("添加成员");
            assertThat(record.detail()).isEqualTo("角色：读写");
        });
    }

    private interface Step {
        MvcResult perform() throws Exception;
    }

    private MvcResult expectRecord(String category, String event, Step step) throws Exception {
        MvcResult result = expectRecords(List.of(event), step);
        assertThat(scenario.records().get(0).category().zh()).as(event).isEqualTo(category);
        return result;
    }

    /** Performs the step and checks it added exactly these events' records, in any order. */
    private MvcResult expectRecords(List<String> events, Step step) throws Exception {
        int before = scenario.records().size();
        MvcResult result = step.perform();
        List<AuditRecordView> added = scenario.records().subList(0, scenario.records().size() - before);
        assertThat(added).as("records left by %s", events).extracting(record -> record.action().zh())
                .containsExactlyInAnyOrderElementsOf(events);
        return result;
    }
}
