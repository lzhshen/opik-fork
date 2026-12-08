package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-AUD-01 AC-1: each management operation, done through its real endpoint, leaves exactly one record with the
 * category, action, target and detail of rules.md §7 and the result "成功". Real MySQL; only the identity source and
 * the employee directory are the stubs.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class ManagementOperationsAuditTest {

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
    String zhouTing;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        zhouTing = scenario.signIn("zhou.ting", "周婷", "客服部");
    }

    /** One row of the Scenario Outline: who does what, through which endpoint. */
    @FunctionalInterface
    interface Operation {
        void perform(ManagementOperationsAuditTest test) throws Exception;
    }

    static Stream<Arguments> ac1ManagementOperations() {
        return Stream.of(
                Arguments.of("周婷把陈静在 cs-chatbot 的角色改为只读", (Operation) test ->
                                test.scenario.changeMemberRole(test.zhouTing, CS, "chen.jing", "read"),
                        "周婷", "成员与角色", "修改成员角色", "陈静（chen.jing）", CS, "标注 → 只读"),
                Arguments.of("李娜申请只读服务账号 rag-search-prompts", (Operation) test ->
                                test.scenario.applyServiceAccount(test.liNa, RD, "rag-search-prompts", "read",
                                        AuditScenario.RAG_SEARCH_PURPOSE),
                        "李娜", "服务账号与 Key", "申请服务账号", "rag-search-prompts", RD,
                        "角色：只读；用途：搜索服务运行时从提示词库读取提示词"),
                Arguments.of("张伟驳回 rag-search-prompts 并写意见「用途不清」", (Operation) test -> {
                    String id = test.scenario.serviceAccount(test.liNa, RD, "rag-search-prompts", "read",
                            AuditScenario.RAG_SEARCH_PURPOSE);
                    test.scenario.forgetRecords();
                    test.scenario.reject(test.zhangWei, id, "用途不清");
                }, "张伟", "服务账号与 Key", "驳回服务账号申请", "rag-search-prompts", RD, "用途不清"),
                Arguments.of("张伟归档 risk-llm-eval", (Operation) test ->
                                test.scenario.archive(test.zhangWei, RISK),
                        "张伟", "工作区", "归档工作区", "risk-llm-eval", null, null),
                Arguments.of("张伟创建基于标注的自定义角色「外包标注」", (Operation) test ->
                                test.scenario.createCustomRole(test.zhangWei, "外包标注", "annotate"),
                        "张伟", "成员与角色", "创建自定义角色", "外包标注", null, "基于：标注"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ac1ManagementOperations")
    void ac1AManagementOperationLeavesARecord(String when, Operation operation, String actor, String category,
            String action, String target, String workspace, String detail) throws Exception {
        operation.perform(this);

        assertThat(scenario.records()).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo(actor);
            assertThat(record.category().zh()).isEqualTo(category);
            assertThat(record.action().zh()).isEqualTo(action);
            assertThat(record.target()).isEqualTo(target);
            assertThat(record.workspaceName()).isEqualTo(workspace);
            assertThat(record.detail()).isEqualTo(detail);
            assertThat(record.result()).isEqualTo(AuditResult.SUCCESS);
            assertThat(record.result().zh()).isEqualTo("成功");
        });
    }
}
