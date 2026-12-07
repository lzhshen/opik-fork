import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import {
  LI_NA,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const USERS = "/enterprise-api/users";
const COUNTS = "/enterprise-api/workspaces/member-counts";

type UserRow = {
  account: string;
  name: string;
  department: string;
  platformRole: "PLATFORM_ADMIN" | "MEMBER";
  status: "ACTIVE" | "DEACTIVATED";
  lastSignInAt: string | null;
};

const member = (
  account: string,
  name: string,
  department: string,
  lastSignInAt: string,
): UserRow => ({
  account,
  name,
  department,
  platformRole: "MEMBER",
  status: "ACTIVE",
  lastSignInAt,
});

/** fixtures.md: the nine people who signed in, as `GET /enterprise-api/users` lists them. */
const signedInPeople = (): UserRow[] => [
  {
    ...member("zhang.wei", "张伟", "AI 平台部", "2026-12-07T02:00:00Z"),
    platformRole: "PLATFORM_ADMIN",
  },
  member("li.na", "李娜", "研发 · Agent 组", "2026-12-07T02:03:11Z"),
  member("wang.lei", "王磊", "研发 · Agent 组", "2026-12-06T08:00:00Z"),
  member("liu.yang", "刘洋", "产品部", "2026-12-06T07:00:00Z"),
  member("zhou.ting", "周婷", "客服部", "2026-12-05T06:00:00Z"),
  member("chen.jing", "陈静", "客服部", "2026-12-05T05:00:00Z"),
  member("sun.hao", "孙浩", "风控部", "2026-12-04T04:00:00Z"),
  member("lin.yue", "林悦", "风控部", "2026-12-04T03:00:00Z"),
  member("zhao.min", "赵敏", "研发 · 搜索组", "2026-12-03T02:00:00Z"),
];

/** fixtures.md: in how many non-archived workspaces each of them is (张伟 is in none: admins are no members). */
const seededCounts = (): Record<string, number> => ({
  "zhang.wei": 0,
  "li.na": 2,
  "wang.lei": 1,
  "liu.yang": 1,
  "zhou.ting": 1,
  "chen.jing": 1,
  "sun.hao": 1,
  "lin.yue": 1,
  "zhao.min": 0,
});

const matches = (person: UserRow, keyword: string) =>
  [person.name, person.account, person.department].some((field) =>
    field.toLowerCase().includes(keyword.toLowerCase()),
  );

/**
 * The management service with `people` signed in and `counts` workspaces each, `principal` holding the session. The
 * user list and the counts answer platform admins only, as the service does.
 */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA,
  people: UserRow[] = signedInPeople(),
  counts: Record<string, number> = seededCounts(),
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [USERS]: (_init, url) =>
      principal.platformRole !== "PLATFORM_ADMIN"
        ? { status: 403 }
        : {
            status: 200,
            body: people.filter((person) =>
              matches(person, url.searchParams.get("q") ?? ""),
            ),
          },
    [COUNTS]: (_init, url) =>
      principal.platformRole !== "PLATFORM_ADMIN"
        ? { status: 403 }
        : {
            status: 200,
            body: Object.fromEntries(
              url.searchParams
                .getAll("accounts")
                .map((account) => [account, counts[account] ?? 0]),
            ),
          },
  });

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const tableRows = () => screen.getAllByRole("row").slice(1);

/** The row of the person with this account (shown under their name). */
const rowOf = async (account: string) =>
  (await screen.findByText(account, { selector: "td *" })).closest(
    "tr",
  ) as HTMLElement;

const cellsOf = (row: HTMLElement) =>
  within(row)
    .getAllByRole("cell")
    .map((cell) => cell.textContent);

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  switchTo("zh");
  restoreOpik();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

describe("US-USR-01 AC-1: everyone who signed in", () => {
  it("张伟 opens 用户 from the admin console's menu and sees the nine people with all their columns", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/workspaces");

    const menu = await screen.findByRole("navigation", { name: "管理后台" });
    fireEvent.click(within(menu).getByRole("link", { name: "用户" }));

    await waitFor(() => expect(window.location.pathname).toBe("/admin/users"));
    expect(
      await screen.findByRole("heading", { name: "用户" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "凡是登录过的员工都会自动出现在这里。要访问数据，仍需被添加到某个工作区。",
      ),
    ).toBeInTheDocument();
    expect(screen.getByPlaceholderText("搜索用户")).toBeInTheDocument();
    await waitFor(() => expect(tableRows()).toHaveLength(9));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "姓名 / 账号",
      "部门",
      "平台角色",
      "工作区数",
      "最近登录",
      "状态",
    ]);

    const [name, department, role, , lastSignIn, status] = cellsOf(
      await rowOf("li.na"),
    );
    expect(name).toContain("李娜");
    expect(department).toBe("研发 · Agent 组");
    expect(role).toBe("普通成员");
    expect(lastSignIn).toMatch(/^2026-12-0[67] \d{2}:\d{2}:11$/);
    expect(status).toBe("正常");

    const zhangWei = cellsOf(await rowOf("zhang.wei"));
    expect(zhangWei[0]).toContain("我");
    expect(zhangWei[2]).toBe("平台管理员");
  });

  it("shows the list read-only: no control to change a platform role or deactivate anyone", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");

    await waitFor(() => expect(tableRows()).toHaveLength(9));
    tableRows().forEach((row) => {
      expect(within(row).queryByRole("button")).not.toBeInTheDocument();
      expect(within(row).queryByRole("combobox")).not.toBeInTheDocument();
    });
  });
});
