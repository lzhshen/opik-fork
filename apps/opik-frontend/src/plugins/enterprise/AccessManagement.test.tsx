import {
  cleanup,
  fireEvent,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import {
  LI_NA,
  RD_MEMBERS,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  const opikRequests: OpikRequest[] = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** Signs the person in to rd-agent-platform acting with `role`; the management service lists `members` there. */
const signedInToRd = (
  principal: object,
  role: "Manage" | "Write" | "Read",
  members: object[] = RD_MEMBERS,
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/permissions`]: myPermissions(role),
    [`/enterprise-api/workspaces/${RD}/members`]:
      role === "Manage" ? { status: 200, body: members } : { status: 403 },
  });

const memberRows = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map((row) => row.textContent ?? "");

describe("US-MEM-01 AC-1: a manager sees access management and the member list", () => {
  it("李娜 opens 访问管理 from the left menu and sees her three members", async () => {
    signedInToRd(LI_NA, "Manage");
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(await screen.findByRole("link", { name: "访问管理" }));

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/access`),
    );
    expect(
      await screen.findByRole("heading", { name: "访问管理" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText("管理谁、以及哪些应用可以访问本工作区。"),
    ).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "成员 (3)" })).toHaveAttribute(
      "aria-selected",
      "true",
    );
    await waitFor(() => expect(memberRows()).toHaveLength(3));

    const [liNa, wangLei, liuYang] = screen.getAllByRole("row").slice(1);
    expect(within(liNa).getByText("李娜")).toBeInTheDocument();
    expect(within(liNa).getByText("我")).toBeInTheDocument();
    expect(within(liNa).getByText("管理")).toBeInTheDocument();
    expect(within(liNa).getByText("li.na")).toBeInTheDocument();
    expect(within(liNa).getByText("研发 · Agent 组")).toBeInTheDocument();
    expect(within(liNa).getByText("2026-11-03")).toBeInTheDocument();
    expect(within(wangLei).getByText("王磊")).toBeInTheDocument();
    expect(within(wangLei).getByText("读写")).toBeInTheDocument();
    expect(within(wangLei).queryByText("我")).not.toBeInTheDocument();
    expect(within(liuYang).getByText("刘洋")).toBeInTheDocument();
    expect(within(liuYang).getByText("只读")).toBeInTheDocument();
    expect(within(liuYang).getByText("产品部")).toBeInTheDocument();
    expect(within(liuYang).getByText("2026-11-12")).toBeInTheDocument();
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual(["姓名 / 账号", "部门", "加入时间", "工作区角色"]);
  });
});
