import { expect, test } from "@playwright/test";

import { changedPathsSince, findBoundaryViolations, resolveBaseline } from "../lib/boundary";

// AC-4 · 改动只在自建目录里
test.describe("AC-4 changes stay inside the enterprise directories", () => {
  test("the repository differs from the upstream baseline only under enterprise/ and the plugin folder", () => {
    const baseline = resolveBaseline();

    const violations = findBoundaryViolations(changedPathsSince(baseline));

    expect(violations, `paths outside the allowed directories (baseline ${baseline})`).toEqual([]);
  });

  test("the check rejects open-source paths and the delivery ledger", () => {
    expect(
      findBoundaryViolations([
        "enterprise/management-service/pom.xml",
        "apps/opik-frontend/src/plugins/enterprise/manifest.ts",
        "apps/opik-frontend/vite.config.ts",
        "apps/opik-frontend/src/plugins/.gitignore",
        "apps/opik-frontend/src/plugins/comet/UserMenu.tsx",
        "apps/opik-backend/config.yml",
        "deployment/docker-compose/docker-compose.yaml",
        "enterprise/delivery-status.yaml",
      ]),
    ).toEqual([
      "apps/opik-frontend/vite.config.ts",
      "apps/opik-frontend/src/plugins/.gitignore",
      "apps/opik-frontend/src/plugins/comet/UserMenu.tsx",
      "apps/opik-backend/config.yml",
      "deployment/docker-compose/docker-compose.yaml",
      "enterprise/delivery-status.yaml",
    ]);
  });
});
