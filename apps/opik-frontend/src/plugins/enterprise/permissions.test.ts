import { describe, expect, it } from "vitest";

import { DEFAULT_PERMISSIONS, Permissions } from "@/types/permissions";
import { toOpikPermissions } from "./permissions";
import { ROLE_PERMISSIONS } from "./testing/fakeEnterpriseApi";

type Switch = keyof Permissions;

const ALL_SWITCHES = Object.keys(DEFAULT_PERMISSIONS.permissions) as Switch[];

/** The 34 switches with exactly `on` set, as opik-permission-mapping.md §6 gives them for a role. */
const switchesOn = (...on: Switch[]): Permissions =>
  Object.fromEntries(
    ALL_SWITCHES.map((name) => [name, on.includes(name)]),
  ) as unknown as Permissions;

const READ_SWITCHES: Switch[] = [
  "canViewAlerts",
  "canViewDashboards",
  "canViewDatasets",
  "canViewExperiments",
  "canViewOnlineEvaluationRules",
  "canViewOptimizationRuns",
  "canViewProjectData",
  "canViewPrompts",
];

const MANAGE_ONLY: Switch[] = [
  "canConfigureWorkspaceSettings",
  "canUpdateAIProviders",
];

describe("permission names -> Opik's 34 page switches (US-NAV-02)", () => {
  it("the host has exactly 34 switches", () => {
    expect(ALL_SWITCHES).toHaveLength(34);
  });

  it("Manage turns every switch on", () => {
    expect(toOpikPermissions(ROLE_PERMISSIONS.Manage)).toEqual(
      switchesOn(...ALL_SWITCHES),
    );
  });

  it("Write turns on everything but the workspace settings and AI providers", () => {
    expect(toOpikPermissions(ROLE_PERMISSIONS.Write)).toEqual(
      switchesOn(...ALL_SWITCHES.filter((name) => !MANAGE_ONLY.includes(name))),
    );
  });

  it("Read only sees: no create, edit, delete, annotate, log or playground switch", () => {
    expect(toOpikPermissions(ROLE_PERMISSIONS.Read)).toEqual(
      switchesOn(...READ_SWITCHES),
    );
  });

  it("Annotate sees project data and annotates traces, nothing else (AC-4)", () => {
    const switches = toOpikPermissions(ROLE_PERMISSIONS.Annotate);

    expect(switches).toEqual(
      switchesOn("canViewProjectData", "canAnnotateTraceSpanThread"),
    );
    expect(switches.canCreateDatasets).toBe(false);
  });

  it("playground_use alone opens both playgrounds", () => {
    expect(toOpikPermissions(["playground_use"])).toEqual(
      switchesOn("canUsePlayground", "canViewAgentPlayground"),
    );
  });

  it("no names, or names outside the catalog, turn nothing on", () => {
    expect(toOpikPermissions([])).toEqual(switchesOn());
    expect(
      toOpikPermissions(["made_up_permission", "canCreateProjects", ""]),
    ).toEqual(switchesOn());
  });
});
