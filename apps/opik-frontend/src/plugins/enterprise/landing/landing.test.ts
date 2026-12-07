import { afterEach, describe, expect, it } from "vitest";

import type { Principal } from "../api";
import { decideLanding, readLastWorkspace, rememberLastWorkspace } from ".";

const person = (
  account: string,
  platformRole: Principal["platformRole"] = "MEMBER",
): Principal => ({ account, name: account, department: "", platformRole });

const WANG_LEI = person("wang.lei");
const ZHAO_MIN = person("zhao.min");
const LI_NA = person("li.na");
const LIU_YANG = person("liu.yang");
const ZHANG_WEI = person("zhang.wei", "PLATFORM_ADMIN");

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

describe("where a signed-in person lands (US-AUTH-02)", () => {
  it.each([
    ["王磊", WANG_LEI, [RD], { workspace: RD, redirectTo: `/${RD}/overview` }],
    ["张伟", ZHANG_WEI, [RD, CS, RISK], { redirectTo: "/admin/overview" }],
    ["赵敏", ZHAO_MIN, [], { redirectTo: "/no-workspace" }],
  ])(
    "AC-1: %s signing in lands on their place",
    (_who, principal, myWorkspaces, expected) => {
      for (const pathname of ["/", "/login"]) {
        expect(
          decideLanding({
            principal,
            myWorkspaces,
            pathname,
            lastWorkspace: null,
          }),
        ).toMatchObject(expected);
      }
    },
  );

  it("AC-1: stays on the place once there", () => {
    expect(
      decideLanding({
        principal: ZHANG_WEI,
        myWorkspaces: [RD],
        pathname: "/admin/workspaces",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "admin" });
    expect(
      decideLanding({
        principal: ZHAO_MIN,
        myWorkspaces: [],
        pathname: "/no-workspace",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "no-workspace" });
    expect(
      decideLanding({
        principal: WANG_LEI,
        myWorkspaces: [RD],
        pathname: `/${RD}/overview`,
        lastWorkspace: null,
      }),
    ).toEqual({ page: "workspace", workspace: RD });
  });

  it("someone without a workspace never reaches a workspace or the admin console", () => {
    for (const pathname of [`/${RD}/projects`, "/admin/workspaces"]) {
      expect(
        decideLanding({
          principal: ZHAO_MIN,
          myWorkspaces: [],
          pathname,
          lastWorkspace: null,
        }),
      ).toEqual({ page: "no-workspace", redirectTo: "/no-workspace" });
    }
  });

  it("AC-3: once added to a workspace the next sign-in enters it", () => {
    expect(
      decideLanding({
        principal: ZHAO_MIN,
        myWorkspaces: [RD],
        pathname: "/no-workspace",
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
  });

  it("AC-4: with several workspaces returns to the last one", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD, CS],
        pathname: "/",
        lastWorkspace: CS,
      }),
    ).toEqual({
      page: "workspace",
      workspace: CS,
      redirectTo: `/${CS}/overview`,
    });
  });

  it("AC-5: a last workspace that can no longer be entered falls back to the first one", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD],
        pathname: "/",
        lastWorkspace: CS,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
  });

  it("AC-6: an address of a workspace they cannot enter goes back to theirs", () => {
    expect(
      decideLanding({
        principal: LIU_YANG,
        myWorkspaces: [RD],
        pathname: `/${CS}/projects`,
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
  });

  it("an address inside one of their workspaces is kept, so a re-login returns there (US-AUTH-01 AC-6)", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD, CS],
        pathname: `/${RD}/projects`,
        lastWorkspace: CS,
      }),
    ).toEqual({ page: "workspace", workspace: RD });
  });

  it("a platform admin enters any unarchived workspace but is sent back to the admin console overview from others", () => {
    expect(
      decideLanding({
        principal: ZHANG_WEI,
        myWorkspaces: [RD, RISK],
        pathname: `/${RISK}/projects`,
        lastWorkspace: null,
      }),
    ).toEqual({ page: "workspace", workspace: RISK });
    for (const pathname of [`/${CS}/projects`, "/no-workspace", "/admin"]) {
      expect(
        decideLanding({
          principal: ZHANG_WEI,
          myWorkspaces: [RD, RISK],
          pathname,
          lastWorkspace: null,
        }),
      ).toEqual({ page: "admin", redirectTo: "/admin/overview" });
    }
  });

  it("a member opening the admin console goes to their workspace", () => {
    expect(
      decideLanding({
        principal: LIU_YANG,
        myWorkspaces: [RD],
        pathname: "/admin/workspaces",
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
  });
});

describe("the last workspace a person was in", () => {
  afterEach(() => window.localStorage.clear());

  it("is remembered per person in this browser", () => {
    rememberLastWorkspace("li.na", CS);
    rememberLastWorkspace("wang.lei", RD);

    expect(readLastWorkspace("li.na")).toBe(CS);
    expect(readLastWorkspace("wang.lei")).toBe(RD);
    expect(readLastWorkspace("zhao.min")).toBeNull();
  });
});

describe("the admin console's service account page (US-SA-02)", () => {
  it("AC-1: a platform admin opening it stays there", () => {
    expect(
      decideLanding({
        principal: ZHANG_WEI,
        myWorkspaces: [RD],
        pathname: "/admin/service-accounts",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "admin" });
  });

  it("a platform admin opening an admin address that is no page is sent to the overview", () => {
    expect(
      decideLanding({
        principal: ZHANG_WEI,
        myWorkspaces: [RD],
        pathname: "/admin/no-such-page",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "admin", redirectTo: "/admin/overview" });
  });

  it("AC-7: anyone else opening it is sent to their workspace, or to the no-workspace page", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD],
        pathname: "/admin/service-accounts",
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
    expect(
      decideLanding({
        principal: ZHAO_MIN,
        myWorkspaces: [],
        pathname: "/admin/service-accounts",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "no-workspace", redirectTo: "/no-workspace" });
  });
});

describe("the admin console overview (US-ADM-01)", () => {
  it("AC-1: 张伟 signing in lands on the overview, from wherever he arrives", () => {
    for (const pathname of ["/", "/login", "/admin", "/admin/xxx"]) {
      expect(
        decideLanding({
          principal: ZHANG_WEI,
          myWorkspaces: [RD, CS, RISK],
          pathname,
          lastWorkspace: null,
        }),
      ).toEqual({ page: "admin", redirectTo: "/admin/overview" });
    }
  });

  it("AC-1: a platform admin already on a page of the admin console stays there", () => {
    for (const pathname of [
      "/admin/overview",
      "/admin/workspaces",
      "/admin/service-accounts",
    ]) {
      expect(
        decideLanding({
          principal: ZHANG_WEI,
          myWorkspaces: [RD],
          pathname,
          lastWorkspace: null,
        }),
      ).toEqual({ page: "admin" });
    }
  });

  it("李娜 and 赵敏 opening the overview are sent away from it", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD, CS],
        pathname: "/admin/overview",
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
    expect(
      decideLanding({
        principal: ZHAO_MIN,
        myWorkspaces: [],
        pathname: "/admin/overview",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "no-workspace", redirectTo: "/no-workspace" });
  });
});

describe("the admin console's settings page (US-SET-01)", () => {
  it("a platform admin opening it stays there", () => {
    expect(
      decideLanding({
        principal: ZHANG_WEI,
        myWorkspaces: [RD],
        pathname: "/admin/settings",
        lastWorkspace: null,
      }),
    ).toEqual({ page: "admin" });
  });

  it("AC-5: 李娜 opening it is sent to her workspace", () => {
    expect(
      decideLanding({
        principal: LI_NA,
        myWorkspaces: [RD, CS],
        pathname: "/admin/settings",
        lastWorkspace: null,
      }),
    ).toEqual({
      page: "workspace",
      workspace: RD,
      redirectTo: `/${RD}/overview`,
    });
  });
});
