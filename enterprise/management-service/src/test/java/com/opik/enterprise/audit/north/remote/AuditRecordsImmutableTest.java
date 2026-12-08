package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.south.AuditRecordMapper;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * US-AUD-01 AC-7: nothing can change or delete an audit record. The management service maps no PUT, PATCH or DELETE
 * under any audit path (asked even of a platform admin, the records stay as they were), and neither the audit
 * service nor its table access offers a way to; US-AUD-02's log only reads. US-AUD-03's daily purge is the only
 * delete, and it clears by age alone.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class AuditRecordsImmutableTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    AuditScenario scenario;
    String zhangWei;

    @BeforeEach
    void seed() throws Exception {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        scenario.archive(zhangWei, RD);
    }

    @Test
    void ac7ZhangWeiFindsNoEndpointThatChangesOrDeletesARecord() throws Exception {
        List<AuditRecordView> before = scenario.records();
        assertThat(before).hasSize(1);
        String code = before.get(0).recordCode();
        String seq = code.substring("AUD-".length());

        for (String path : List.of("/enterprise-api/audit-records/" + code, "/enterprise-api/audit-records/" + seq,
                "/enterprise-api/audit-records", "/enterprise-api/audit/records/" + code,
                "/enterprise-api/audit/" + code)) {
            for (MockHttpServletRequestBuilder request : List.of(put(path), patch(path), delete(path))) {
                int status = scenario.send(zhangWei, request, "{\"detail\":\"改过\"}").getResponse().getStatus();
                assertThat(status).as("%s %s", request, path).isIn(404, 405);
            }
        }

        assertThat(scenario.records()).isEqualTo(before);
    }

    @Test
    void ac7NoEndpointOfTheServiceChangesOrDeletesAnythingUnderAudit() {
        // The settings page's retention (/enterprise-api/settings/audit-retention, US-AUD-03) is a setting, not a record.
        assertThat(mappings.getHandlerMethods().keySet())
                .filteredOn(info -> info.getPatternValues().stream()
                        .anyMatch(path -> path.startsWith("/enterprise-api/audit")))
                .allSatisfy(info -> assertThat(info.getMethodsCondition().getMethods())
                        .doesNotContainAnyElementsOf(Set.of(RequestMethod.PUT, RequestMethod.PATCH,
                                RequestMethod.DELETE)));
    }

    @Test
    void ac7TheAuditTrailOnlyAppendsAndReadsAndClearsByAgeAlone() {
        assertThat(publicMethodsOf(AuditAppService.class)).containsExactlyInAnyOrder("append", "listRecords", "search",
                "listWorkspaceRecords", "getRetention", "changeRetention", "purgeExpiredRecords");
        assertThat(Arrays.stream(AuditRecordMapper.class.getDeclaredMethods()))
                .noneMatch(method -> method.isAnnotationPresent(Update.class));
        // US-AUD-03: the retention purge is the one delete, and it takes nothing but a cutoff time.
        assertThat(Arrays.stream(AuditRecordMapper.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Delete.class)))
                .singleElement()
                .satisfies(method -> assertThat(method.getParameterTypes()).containsExactly(Instant.class));
    }

    private static Stream<String> publicMethodsOf(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()) && !method.isSynthetic())
                .map(Method::getName);
    }
}
