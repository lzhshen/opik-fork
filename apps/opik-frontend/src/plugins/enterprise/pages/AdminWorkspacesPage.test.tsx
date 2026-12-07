import { cleanup, screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import {
  LI_NA,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "../testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "../testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

/** fixtures.md as `GET /enterprise-api/workspaces` answers it to a platform admin. */
const SEEDED = [
  {
    name: RD,
    status: "ACTIVE",
    managers: [{ account: "li.na", name: "李娜" }],
    memberCount: 3,
    serviceAccountCount: 0,
    createdAt: "2026-11-03T09:00:00Z",
  },
  {
    name: CS,
    status: "ACTIVE",
    managers: [{ account: "zhou.ting", name: "周婷" }],
    memberCount: 3,
    serviceAccountCount: 0,
    createdAt: "2026-11-08T09:00:00Z",
  },
  {
    name: RISK,
    status: "ACTIVE",
    managers: [{ account: "sun.hao", name: "孙浩" }],
    memberCount: 1,
    serviceAccountCount: 0,
    createdAt: "2026-11-20T09:00:00Z",
  },
];

const PROJECTS = { [RD]: 3, [CS]: 2, [RISK]: 1 };

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, () => 200, PROJECTS);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

const requested = (spy: ReturnType<typeof fakeEnterpriseApi>, path: string) =>
  spy.mock.calls.some(
    ([input]) => new URL(String(input), "http://localhost").pathname === path,
  );

/** 张伟 signed in, with the management service holding these workspaces. */
const zhangWeiWith = (workspaces: object[]) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS, RISK),
    "/enterprise-api/workspaces": { status: 200, body: workspaces },
  });

/** The table row of this workspace, once the list has loaded. */
const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td *, td" })).closest(
    "tr",
  ) as HTMLElement;

const projectsCell = (row: HTMLElement) => within(row).getAllByRole("cell")[3];

describe("US-WS-01 AC-1: the admin console is only for platform admins", () => {
  it("李娜 opening the admin console is sent back to her workspace, and the workspace list is never asked for", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
      "/enterprise-api/workspaces": { status: 403 },
    });
    await openInBrowser("/admin/workspaces");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(
      screen.queryByRole("button", { name: "创建工作区" }),
    ).not.toBeInTheDocument();
    expect(requested(fetchSpy, "/enterprise-api/workspaces")).toBe(false);
  });
});

describe("US-WS-01 AC-2: the workspace list", () => {
  it("shows every workspace with its managers, members, projects, service accounts and creation date", async () => {
    zhangWeiWith(SEEDED);
    await openInBrowser("/admin/workspaces");

    const table = await screen.findByRole("table");
    ["名称", "管理者", "成员数", "项目数", "服务账号", "创建时间"].forEach(
      (column) =>
        expect(
          within(table).getByRole("columnheader", { name: column }),
        ).toBeInTheDocument(),
    );
    const rd = await rowOf(RD);
    expect(within(rd).getByText("李娜")).toBeInTheDocument();
    expect(
      within(rd)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ).toEqual([RD, "李娜", "3", expect.any(String), "0", "2026-11-03"]);
    await waitFor(() => expect(projectsCell(rd)).toHaveTextContent("3"));
    expect(within(await rowOf(CS)).getByText("周婷")).toBeInTheDocument();
    expect(within(await rowOf(RISK)).getByText("孙浩")).toBeInTheDocument();
  });

  it("asks Opik for each workspace's projects in that workspace, and nothing for an archived one", async () => {
    zhangWeiWith([...SEEDED.slice(0, 2), { ...SEEDED[2], status: "ARCHIVED" }]);
    await openInBrowser("/admin/workspaces");

    const risk = await rowOf(RISK);
    const cs = await rowOf(CS);
    expect(within(risk).getByText("已归档")).toBeInTheDocument();
    await waitFor(() => expect(projectsCell(cs)).toHaveTextContent("2"));
    expect(projectsCell(risk)).toHaveTextContent("—");
    const projectRequests = opikRequests.filter(({ url }) =>
      url.includes("/v1/private/projects"),
    );
    expect(projectRequests.map(({ workspace }) => workspace).sort()).toEqual(
      [CS, RD].sort(),
    );
  });

  it("shows 无管理者 for a workspace without managers", async () => {
    zhangWeiWith([{ ...SEEDED[2], managers: [], memberCount: 0 }]);
    await openInBrowser("/admin/workspaces");

    expect(within(await rowOf(RISK)).getByText("无管理者")).toBeInTheDocument();
  });
});
