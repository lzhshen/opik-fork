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
import { toast } from "@/ui/use-toast";
import { useLocale } from "./i18n";
import {
  LI_NA,
  RD_MEMBERS,
  RD_SERVICE_ACCOUNTS,
  WANG_LEI,
  ZHANG_WEI,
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
const RD_RECORDS = `/enterprise-api/workspaces/${RD}/audit-records`;
const REJECTION_REASON = "请说明是线上还是调试用";

/** An instant given as the browser's wall-clock time, so the page shows it back as written. */
const local = (wallClock: string) => new Date(wallClock).toISOString();

const record = (
  n: number,
  wallClock: string,
  actor: string,
  actorAccount: string | null,
  category: string,
  action: [code: string, zh: string, en: string],
  target: string | null,
  detail: string | null,
  result: "SUCCESS" | "FAILURE" = "SUCCESS",
) => ({
  recordCode: `AUD-${n}`,
  occurredAt: local(wallClock),
  actor,
  actorAccount,
  category,
  action: { code: action[0], zh: action[1], en: action[2] },
  target,
  workspaceName: RD,
  detail,
  result,
});

/**
 * rd-agent-platform's records as the management service answers its managers, newest first and without the source
 * IP: 张伟 rejected rag-search-prompts after 李娜 applied for it, and fixtures.md's other samples of the workspace.
 */
const RD_LOG = [
  record(
    112,
    "2026-12-02T11:00:00",
    "李娜",
    "li.na",
    "MEMBER",
    ["MEMBER_ROLE_CHANGED", "修改成员角色", "Changed member role"],
    "刘洋（liu.yang）",
    "只读 → 标注",
  ),
  record(
    111,
    "2026-12-02T10:30:00",
    "张伟",
    "zhang.wei",
    "SERVICE_ACCOUNT",
    [
      "SERVICE_ACCOUNT_REJECTED",
      "驳回服务账号申请",
      "Rejected service account request",
    ],
    "rag-search-prompts",
    REJECTION_REASON,
  ),
  record(
    110,
    "2026-12-02T10:00:00",
    "李娜",
    "li.na",
    "MEMBER",
    ["MEMBERS_ADDED", "添加成员", "Added members"],
    "刘洋（liu.yang）",
    "角色：只读",
  ),
  record(
    109,
    "2026-12-02T09:50:00",
    "李娜",
    "li.na",
    "SERVICE_ACCOUNT",
    ["SERVICE_ACCOUNT_WITHDRAWN", "撤回服务账号申请", "Withdrew request"],
    "agent-chat-dev",
    null,
  ),
  record(
    108,
    "2026-12-02T09:45:00",
    "李娜",
    "li.na",
    "SERVICE_ACCOUNT",
    ["SERVICE_ACCOUNT_REQUESTED", "申请服务账号", "Requested service account"],
    "agent-chat-dev",
    "角色：只读；用途：调试",
  ),
  record(
    107,
    "2026-12-02T09:40:02",
    "李娜",
    "li.na",
    "SERVICE_ACCOUNT",
    ["SERVICE_ACCOUNT_REQUESTED", "申请服务账号", "Requested service account"],
    "rag-search-prompts",
    "角色：只读；用途：搜索服务运行时从提示词库读取提示词",
  ),
  record(
    104,
    "2026-12-01T11:05:27",
    "ci-regression-eval",
    null,
    "AUTH",
    ["API_KEY_REJECTED", "API Key 请求被拒绝", "API key request rejected"],
    null,
    "原因：使用了已删除的 Key",
    "FAILURE",
  ),
];

/** The management service: the activity log answers rd-agent-platform's managers and platform admins only. */
const managementService = (
  principal: typeof LI_NA | typeof WANG_LEI | typeof ZHANG_WEI,
  role: "Manage" | "Write",
  log: object[] = RD_LOG,
) => {
  const logRequests: URL[] = [];
  const allowed = role === "Manage";
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]: myPermissions(role),
    [`/enterprise-api/workspaces/${RD}/members`]: allowed
      ? { status: 200, body: RD_MEMBERS }
      : { status: 403 },
    [`/enterprise-api/workspaces/${RD}/service-accounts`]: allowed
      ? { status: 200, body: RD_SERVICE_ACCOUNTS }
      : { status: 403 },
    [RD_RECORDS]: (_init, url) => {
      logRequests.push(url);
      if (!allowed) return { status: 403 };
      const limit = url.searchParams.get("limit");
      return {
        status: 200,
        body: { records: limit ? log.slice(0, Number(limit)) : log },
      };
    },
  });
  return { logRequests };
};

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

/** The header cells and, for each body row, its cells' text, of the table inside `container`. */
const tableOf = (container: HTMLElement) => {
  const table = within(container).getByRole("table");
  const [header, ...body] = within(table).getAllByRole("row");
  return {
    headers: within(header)
      .getAllByRole("columnheader")
      .map((cell) => cell.textContent),
    rows: body.map((row) =>
      within(row)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ),
    rowElements: body,
  };
};

const SIX_COLUMNS = ["时间", "操作人", "类别", "操作", "对象", "结果"];

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  const opikRequests: OpikRequest[] = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  toast({}).dismiss();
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

/** 李娜 on access management's activity log tab, reached the way she would: by clicking the tab. */
const liNaOpensTheActivityLog = async () => {
  const service = managementService(LI_NA, "Manage");
  await openInBrowser(`/${RD}/access`);
  fireEvent.click(await screen.findByRole("tab", { name: "操作记录" }));
  const panel = await screen.findByRole("tabpanel");
  await waitFor(() =>
    expect(within(panel).getAllByRole("row").length).toBeGreaterThan(1),
  );
  return { panel, ...service };
};

describe("US-AUD-04 AC-1: access management's activity log holds only this workspace", () => {
  it("李娜 sees the callout and this workspace's records, without the workspace and source IP columns", async () => {
    const { panel, logRequests } = await liNaOpensTheActivityLog();

    expect(
      within(panel).getByText(
        "本工作区内的成员、角色、服务账号变更和敏感数据操作记录。点击一行查看详情。",
      ),
    ).toBeInTheDocument();
    const { headers, rows } = tableOf(panel);
    expect(headers).toEqual(SIX_COLUMNS);
    expect(headers).not.toContain("工作区");
    expect(headers).not.toContain("来源 IP");
    expect(rows.map((cells) => cells[3])).toEqual(
      RD_LOG.map(({ action }) => action.zh),
    );
    expect(rows[1]).toEqual([
      "2026-12-02 10:30:00",
      "张伟",
      "服务账号与 Key",
      "驳回服务账号申请",
      "rag-search-prompts",
      "成功",
    ]);
    expect(logRequests.map((url) => url.searchParams.get("limit"))).toEqual(
      logRequests.map(() => null),
    );
  });

  it("?tab=audit opens access management on the activity log", async () => {
    managementService(LI_NA, "Manage");
    await openInBrowser(`/${RD}/access?tab=audit`);

    expect(
      await screen.findByRole("tab", { name: "操作记录" }),
    ).toHaveAttribute("aria-selected", "true");
    expect(await screen.findByText("驳回服务账号申请")).toBeInTheDocument();
  });

  it("with no record yet the log says there is none", async () => {
    managementService(LI_NA, "Manage", []);
    await openInBrowser(`/${RD}/access?tab=audit`);

    expect(await screen.findByText("没有符合条件的记录")).toBeInTheDocument();
  });
});
