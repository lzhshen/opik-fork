package com.opik.enterprise.identity.pl;

/**
 * The admin console overview's user numbers ({@code getUserSummary}): the enrolled employees, and those of them who
 * signed in within the last 7 days. The built-in admin account is in neither (rule 5).
 */
public record UserCounts(int totalCount, int activeLast7DaysCount) {
}
