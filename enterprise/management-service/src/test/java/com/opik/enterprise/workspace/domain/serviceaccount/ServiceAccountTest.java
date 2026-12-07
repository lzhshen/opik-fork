package com.opik.enterprise.workspace.domain.serviceaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation.Rule;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The service account aggregate's own rules (rules.md §4), without Spring or a database. */
class ServiceAccountTest {

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
    private static final String HASH_C91E = "c".repeat(64);
    private static final String HASH_02BD = "d".repeat(64);

    @Test
    void ac2AManagersApplicationWaitsForApprovalWithNoKeys() {
        ServiceAccount applied = ServiceAccount.apply("sa-1", "ws-rd", true, "search-eval-ci",
                ServiceAccountRole.of("Write"), "搜索组流水线写入评测结果", "li.na", NOW);

        assertThat(applied.status()).isEqualTo(ServiceAccountStatus.PENDING_APPROVAL);
        assertThat(applied.name()).isEqualTo("search-eval-ci");
        assertThat(applied.role()).isEqualTo(ServiceAccountRole.WRITE);
        assertThat(applied.purpose()).isEqualTo("搜索组流水线写入评测结果");
        assertThat(applied.requestedBy()).isEqualTo("li.na");
        assertThat(applied.keyCount()).isZero();
        assertThat(applied.lastUsedAt()).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void ac3ANameIsRequired(String name) {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", true, name, ServiceAccountRole.READ,
                "搜索组流水线写入评测结果", "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NAME_REQUIRED));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void ac3APurposeIsRequired(String purpose) {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", true, "search-eval-ci",
                ServiceAccountRole.READ, purpose, "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.PURPOSE_REQUIRED));
    }

    @Test
    void anArchivedWorkspaceTakesNoApplication() {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", false, "search-eval-ci",
                ServiceAccountRole.READ, "搜索组流水线写入评测结果", "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.WORKSPACE_ARCHIVED));
    }

    @ParameterizedTest
    @CsvSource({"Read, READ", "read, READ", "Write, WRITE", "write, WRITE"})
    void ac4OnlyReadAndWriteAreAccepted(String asked, ServiceAccountRole expected) {
        assertThat(ServiceAccountRole.of(asked)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Manage", "manage", "Annotate", "评测员", "custom"})
    void ac4NoOtherRoleIsAccepted(String asked) {
        assertThatThrownBy(() -> ServiceAccountRole.of(asked))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.ROLE_NOT_ALLOWED));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void ac4ReadIsTheDefault(String asked) {
        assertThat(ServiceAccountRole.of(asked)).isEqualTo(ServiceAccountRole.READ);
    }

    @Test
    void ac5APendingApplicationCanBeWithdrawn() {
        ServiceAccount pending = ServiceAccount.apply("sa-1", "ws-rd", true, "rag-search-prompts",
                ServiceAccountRole.READ, "搜索服务运行时从提示词库读取提示词", "li.na", NOW);

        assertThatCode(pending::withdraw).doesNotThrowAnyException();
    }

    @Test
    void ac5AnActiveServiceAccountCannotBeWithdrawn() {
        assertThatThrownBy(() -> active().withdraw())
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NOT_PENDING));
    }

    @Test
    void ac6APendingServiceAccountGetsNoKey() {
        ServiceAccount pending = ServiceAccount.apply("sa-1", "ws-rd", true, "rag-search-prompts",
                ServiceAccountRole.READ, "搜索服务运行时从提示词库读取提示词", "li.na", NOW);

        assertThatThrownBy(() -> pending.issueKey(true, "k-new", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NOT_ACTIVE));
        assertThat(pending.keyCount()).isZero();
    }

    @Test
    void anActiveServiceAccountsKeysCountAndTellWhenLastUsed() {
        assertThat(active().keyCount()).isEqualTo(2);
        assertThat(active().lastUsedAt()).contains(Instant.parse("2026-12-06T10:00:00Z"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"用途明确，只读够用"})
    void sa02Ac3Ac5APendingApplicationIsApprovedIntoEffectWithNoKeyCommentOrNot(String comment) {
        ServiceAccount approved = pending().approve(true, comment);

        assertThat(approved.status()).isEqualTo(ServiceAccountStatus.ACTIVE);
        assertThat(approved.id()).isEqualTo("sa-1");
        assertThat(approved.name()).isEqualTo("rag-search-prompts");
        assertThat(approved.role()).isEqualTo(ServiceAccountRole.READ);
        assertThat(approved.requestedBy()).isEqualTo("li.na");
        assertThat(approved.keyCount()).isZero();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"请说明是线上还是调试用"})
    void sa02Ac4Ac5APendingApplicationCanBeRejectedCommentOrNot(String comment) {
        assertThatCode(() -> pending().reject(comment)).doesNotThrowAnyException();
    }

    @Test
    void sa02AnApplicationInAnArchivedWorkspaceIsNotApproved() {
        assertThatThrownBy(() -> pending().approve(false, null))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.WORKSPACE_ARCHIVED));
    }

    @Test
    void sa02AServiceAccountInEffectIsNeitherApprovedNorRejectedAgain() {
        assertThatThrownBy(() -> active().approve(true, null))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NOT_PENDING));
        assertThatThrownBy(() -> active().reject(null))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NOT_PENDING));
    }

    @Test
    void sa03Ac1AnActiveServiceAccountIssuesAKeyWhoseSecretIsHandedOutOnceAndOnlyItsDigestIsKept() {
        IssuedKey issued = active().issueKey(true, "k-new", NOW);

        assertThat(issued.secret()).matches("opik_sa_[0-9a-f]{32}");
        assertThat(issued.key().id()).isEqualTo("k-new");
        assertThat(issued.key().prefix()).isEqualTo(issued.secret().substring(0, 12)).startsWith("opik_sa_");
        assertThat(issued.key().secretHash()).isEqualTo(sha256(issued.secret()));
        assertThat(issued.key().createdAt()).isEqualTo(NOW);
        assertThat(issued.key().lastUsed()).isEmpty();
        assertThat(issued.key().toString()).doesNotContain(issued.secret());
        assertThat(issued.toString()).doesNotContain(issued.secret());
        assertThat(issued.serviceAccount().keyCount()).isEqualTo(3);
        assertThat(issued.serviceAccount().keys()).contains(issued.key());
    }

    @Test
    void sa03Ac1EveryKeyIssuedHasItsOwnSecret() {
        ServiceAccount account = active();

        assertThat(account.issueKey(true, "k-a", NOW).secret())
                .isNotEqualTo(account.issueKey(true, "k-b", NOW).secret());
    }

    @Test
    void sa03AnArchivedWorkspacesServiceAccountGetsNoKey() {
        ServiceAccount account = active();

        assertThatThrownBy(() -> account.issueKey(false, "k-new", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.WORKSPACE_ARCHIVED));
        assertThat(account.keyCount()).isEqualTo(2);
    }

    @Test
    void sa03Ac4RevokingAKeyLeavesTheOthers() {
        RevokedKey revoked = active().revokeKey("k-1");

        assertThat(revoked.key().prefix()).isEqualTo("opik_sa_c91e");
        assertThat(revoked.serviceAccount().keyCount()).isEqualTo(1);
        assertThat(revoked.serviceAccount().keys()).extracting(ApiKey::prefix).containsExactly("opik_sa_02bd");
    }

    @Test
    void sa03Ac4AKeyTheServiceAccountDoesNotHaveIsNotFound() {
        ServiceAccount account = active();

        assertThatThrownBy(() -> account.revokeKey("k-of-another-account"))
                .isInstanceOf(ApiKeyNotFoundException.class);
        assertThat(account.keyCount()).isEqualTo(2);
    }

    @Test
    void sa03Ac7APlatformAdminsServiceAccountIsInEffectAtOnceWithItsFirstKey() {
        IssuedKey created = ServiceAccount.createActive("sa-9", "ws-rd", true, "search-eval-ci",
                ServiceAccountRole.of("Write"), "搜索组流水线写入评测结果", "zhang.wei", NOW, "k-first");

        ServiceAccount account = created.serviceAccount();
        assertThat(account.status()).isEqualTo(ServiceAccountStatus.ACTIVE);
        assertThat(account.name()).isEqualTo("search-eval-ci");
        assertThat(account.role()).isEqualTo(ServiceAccountRole.WRITE);
        assertThat(account.purpose()).isEqualTo("搜索组流水线写入评测结果");
        assertThat(account.requestedBy()).isEqualTo("zhang.wei");
        assertThat(account.keys()).containsExactly(created.key());
        assertThat(created.key().id()).isEqualTo("k-first");
        assertThat(created.secret()).startsWith(created.key().prefix());
        assertThat(created.key().secretHash()).isEqualTo(sha256(created.secret()));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(nullValues = "NULL", value = {
            "archived workspace, false, search-eval-ci, 搜索组流水线写入评测结果, WORKSPACE_ARCHIVED",
            "blank name,         true,  '  ',           搜索组流水线写入评测结果, NAME_REQUIRED",
            "no name,            true,  NULL,           搜索组流水线写入评测结果, NAME_REQUIRED",
            "blank purpose,      true,  search-eval-ci, '',                       PURPOSE_REQUIRED"})
    void sa03Ac7APlatformAdminsServiceAccountFollowsTheSameRules(String situation, boolean workspaceUsable,
            String name, String purpose, Rule rule) {
        assertThatThrownBy(() -> ServiceAccount.createActive("sa-9", "ws-rd", workspaceUsable, name,
                ServiceAccountRole.WRITE, purpose, "zhang.wei", NOW, "k-first"))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(rule));
    }

    @Test
    void sa04AnAccountInEffectOwnsEachOfItsKeysByTheSecretsDigest() {
        IssuedKey first = ServiceAccount.createActive("sa-9", "ws-rd", true, "ci-regression-eval",
                ServiceAccountRole.WRITE, "CI", "zhang.wei", NOW, "k-first");
        IssuedKey second = first.serviceAccount().issueKey(true, "k-second", NOW);
        ServiceAccount holder = second.serviceAccount();

        assertThat(holder.keyFor(first.secret())).map(ApiKey::id).contains("k-first");
        assertThat(holder.keyFor(second.secret())).map(ApiKey::id).contains("k-second");
        assertThat(ApiKey.digestOf(first.secret())).isEqualTo(sha256(first.secret()));
    }

    @Test
    void sa04AMadeUpOrDeletedSecretIsNotOwned() {
        IssuedKey first = ServiceAccount.createActive("sa-9", "ws-rd", true, "ci-regression-eval",
                ServiceAccountRole.WRITE, "CI", "zhang.wei", NOW, "k-first");
        IssuedKey second = first.serviceAccount().issueKey(true, "k-second", NOW);
        ServiceAccount afterRevoke = second.serviceAccount().revokeKey("k-first").serviceAccount();

        assertThat(afterRevoke.keyFor(first.secret())).as("deleted key").isEmpty();
        assertThat(afterRevoke.keyFor(second.secret())).as("its other key").isPresent();
        assertThat(afterRevoke.keyFor("opik_sa_" + "0".repeat(32))).as("made up").isEmpty();
        assertThat(afterRevoke.keyFor(null)).isEmpty();
    }

    @Test
    void sa04AnAccountNotInEffectOwnsNoKey() {
        IssuedKey issued = ServiceAccount.createActive("sa-9", "ws-rd", true, "rag-search-prompts",
                ServiceAccountRole.READ, "search", "zhang.wei", NOW, "k-first");
        ServiceAccount notInEffect = ServiceAccount.of("sa-9", "ws-rd", "rag-search-prompts",
                ServiceAccountRole.READ, "search", ServiceAccountStatus.PENDING_APPROVAL, "li.na", NOW,
                issued.serviceAccount().keys());

        assertThat(notInEffect.keyFor(issued.secret())).isEmpty();
    }

    @Test
    void sa05AServiceAccountInEffectCanBeDeleted() {
        assertThatCode(() -> active().delete()).doesNotThrowAnyException();
    }

    @Test
    void sa05AnApplicationWaitingForApprovalCannotBeDeleted() {
        assertThatThrownBy(() -> pending().delete())
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NOT_ACTIVE));
    }

    private static String sha256(String text) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ServiceAccount pending() {
        return ServiceAccount.apply("sa-1", "ws-rd", true, "rag-search-prompts", ServiceAccountRole.READ,
                "搜索服务运行时从提示词库读取提示词", "li.na", NOW);
    }

    private static ServiceAccount active() {
        return ServiceAccount.of("sa-2", "ws-rd", "ci-regression-eval", ServiceAccountRole.WRITE,
                "CI 流水线跑回归评测，写入实验结果", ServiceAccountStatus.ACTIVE, "li.na", NOW,
                List.of(new ApiKey("k-1", "opik_sa_c91e", HASH_C91E, NOW, Instant.parse("2026-12-06T10:00:00Z")),
                        new ApiKey("k-2", "opik_sa_02bd", HASH_02BD, NOW, null)));
    }
}
