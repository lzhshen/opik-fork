import { defineConfig, devices } from "@playwright/test";

/**
 * Projects map to the stack each acceptance scenario needs:
 * - boundary: no containers (AC-4)
 * - example-app: no containers, the agent-chat example built, started and stopped as its README says (US-ING-01 AC-5)
 * - enterprise: the enterprise stack from enterprise/deploy/up.sh (AC-1, AC-2)
 * - enterprise-locale: same stack, login page language (EN-04)
 * - enterprise-roles: same stack, Opik's own pages and API follow the role (US-NAV-02)
 * - enterprise-onboarding: same stack, scenario one end to end and the role smoke list (US-ACC-01)
 * - enterprise-keys: same stack, applications calling Opik with service account keys (US-SA-04)
 * - enterprise-sa-delete: same stack, deleting a service account refuses its keys and keeps its data (US-SA-05); runs
 *   after enterprise-keys, which uses the same service account
 * - enterprise-ingestion: same stack, the agent-chat example reporting traces with a service account key (US-ING-01)
 * - enterprise-app-ingestion: same stack, scenario two end to end, from the application to the trace (US-ACC-02)
 * - enterprise-fail-closed: same stack, stops management-service while it runs (AC-3); runs after the others
 * - open-source: the stack from `enterprise/deploy/up.sh --open-source` (AC-5)
 * enterprise/e2e/run.sh brings each stack up and down around its projects.
 */
export default defineConfig({
  testDir: "./tests",
  fullyParallel: false,
  workers: 1,
  reporter: [["list"]],
  timeout: 60_000,
  use: {
    ...devices["Desktop Chrome"],
    baseURL: process.env.OPIK_BASE_URL,
    trace: "retain-on-failure",
  },
  projects: [
    { name: "boundary", testMatch: /boundary\.spec\.ts/ },
    { name: "example-app", testMatch: /agent-chat-example\.spec\.ts/ },
    { name: "enterprise", testMatch: /enterprise-stack\.spec\.ts/ },
    { name: "enterprise-locale", testMatch: /locale\.spec\.ts/ },
    { name: "enterprise-roles", testMatch: /opik-pages-by-role\.spec\.ts/ },
    { name: "enterprise-onboarding", testMatch: /onboarding\.spec\.ts/ },
    { name: "enterprise-keys", testMatch: /service-account-key-auth\.spec\.ts/ },
    {
      name: "enterprise-sa-delete",
      testMatch: /service-account-delete\.spec\.ts/,
      dependencies: ["enterprise-keys"],
    },
    { name: "enterprise-ingestion", testMatch: /agent-chat-ingestion\.spec\.ts/, timeout: 120_000 },
    { name: "enterprise-app-ingestion", testMatch: /app-ingestion\.spec\.ts/, timeout: 120_000 },
    {
      name: "enterprise-fail-closed",
      testMatch: /management-service-down\.spec\.ts/,
      dependencies: [
        "enterprise",
        "enterprise-locale",
        "enterprise-roles",
        "enterprise-onboarding",
        "enterprise-keys",
        "enterprise-sa-delete",
        "enterprise-ingestion",
        "enterprise-app-ingestion",
      ],
    },
    { name: "open-source", testMatch: /open-source\.spec\.ts/ },
  ],
});
