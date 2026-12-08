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
import type { AuditRecord } from "./api";
import { useLocale } from "./i18n";
import {
  LI_NA,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";
const RECORDS = "/enterprise-api/audit-records";
const EXPORT = "/enterprise-api/audit-records/export";

/** An instant given as the browser's wall-clock time, so the page shows it back as written. */
const local = (wallClock: string) => new Date(wallClock).toISOString();

const action = (code: string, zh: string, en: string) => ({ code, zh, en });

/** fixtures.md's seven audit samples as the management service answers them, newest first ("today" is 2026-12-02). */
const SAMPLES: AuditRecord[] = [
  {
    recordCode: "AUD-107",
    occurredAt: local("2026-12-02T09:40:02"),
    actor: "李娜",
    actorAccount: "li.na",
    category: "SERVICE_ACCOUNT",
    action: action(
      "SERVICE_ACCOUNT_REQUESTED",
      "申请服务账号",
      "Requested service account",
    ),
    target: "rag-search-prompts",
    workspaceName: RD,
    detail: "角色：只读；用途：搜索服务运行时从提示词库读取提示词",
    sourceIp: "10.20.3.24",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-106",
    occurredAt: local("2026-12-01T17:20:41"),
    actor: "周婷",
    actorAccount: "zhou.ting",
    category: "MEMBER",
    action: action(
      "MEMBER_ROLE_CHANGED",
      "修改成员角色",
      "Changed member role",
    ),
    target: "陈静（chen.jing）",
    workspaceName: CS,
    detail: "只读 → 标注",
    sourceIp: "10.20.5.12",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-105",
    occurredAt: local("2026-12-01T16:02:13"),
    actor: "吴强",
    actorAccount: "wu.qiang",
    category: "AUTH",
    action: action("SIGN_IN_FAILED", "登录失败", "Sign-in failed"),
    target: null,
    workspaceName: null,
    detail: "原因：身份源拒绝",
    sourceIp: "10.20.7.31",
    result: "FAILURE",
  },
  {
    recordCode: "AUD-104",
    occurredAt: local("2026-12-01T11:05:27"),
    actor: "ci-regression-eval",
    actorAccount: null,
    category: "AUTH",
    action: action(
      "API_KEY_REJECTED",
      "API Key 请求被拒绝",
      "API key request rejected",
    ),
    target: null,
    workspaceName: RD,
    detail: "原因：使用了已删除的 Key",
    sourceIp: "10.30.8.15",
    result: "FAILURE",
  },
  {
    recordCode: "AUD-103",
    occurredAt: local("2026-11-22T10:10:10"),
    actor: "张伟",
    actorAccount: "zhang.wei",
    category: "MEMBER",
    action: action(
      "CUSTOM_ROLE_CREATED",
      "创建自定义角色",
      "Created custom role",
    ),
    target: "评测员",
    workspaceName: null,
    detail: "基于：标注",
    sourceIp: "10.20.1.8",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-102",
    occurredAt: local("2026-11-20T09:00:00"),
    actor: "张伟",
    actorAccount: "zhang.wei",
    category: "WORKSPACE",
    action: action("WORKSPACE_CREATED", "创建工作区", "Created workspace"),
    target: RISK,
    workspaceName: null,
    detail: "首位管理者：孙浩",
    sourceIp: "10.20.1.8",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-101",
    occurredAt: local("2026-11-18T18:30:00"),
    actor: "张伟",
    actorAccount: "zhang.wei",
    category: "SETTINGS",
    action: action(
      "PLATFORM_SETTINGS_CHANGED",
      "修改平台设置",
      "Changed platform settings",
    ),
    target: "审计日志保留期",
    workspaceName: null,
    detail: "180 天",
    sourceIp: "10.20.1.8",
    result: "SUCCESS",
  },
];

type Sample = AuditRecord;

/** US-AUD-05: deletions Opik asked about, as the management service records them on 2026-12-02 (path as detail). */
const DATA_OPERATIONS: Sample[] = [
  {
    recordCode: "AUD-111",
    occurredAt: local("2026-12-02T09:55:10"),
    actor: "刘洋",
    actorAccount: "liu.yang",
    category: "DATA",
    action: action("TRACES_DELETED", "删除 trace", "Deleted traces"),
    target: null,
    workspaceName: RD,
    detail: "路径：/v1/private/traces/delete",
    sourceIp: "172.18.0.7",
    result: "FAILURE",
  },
  {
    recordCode: "AUD-110",
    occurredAt: local("2026-12-02T09:52:31"),
    actor: "ci-regression-eval",
    actorAccount: null,
    category: "DATA",
    action: action("TRACES_DELETED", "删除 trace", "Deleted traces"),
    target: null,
    workspaceName: RD,
    detail: "路径：/v1/private/traces/delete",
    sourceIp: "172.18.0.7",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-109",
    occurredAt: local("2026-12-02T09:50:04"),
    actor: "李娜",
    actorAccount: "li.na",
    category: "DATA",
    action: action("PROJECT_DELETED", "删除项目", "Deleted project"),
    target: null,
    workspaceName: RD,
    detail: "路径：/v1/private/projects/0193a1c2",
    sourceIp: "172.18.0.7",
    result: "SUCCESS",
  },
  {
    recordCode: "AUD-108",
    occurredAt: local("2026-12-02T09:45:00"),
    actor: "王磊",
    actorAccount: "wang.lei",
    category: "DATA",
    action: action("TRACES_DELETED", "删除 trace", "Deleted traces"),
    target: null,
    workspaceName: RD,
    detail: "路径：/v1/private/traces/delete",
    sourceIp: "172.18.0.7",
    result: "SUCCESS",
  },
];

/** The first day each range keeps, "today" being 2026-12-02 (rules.md §7: whole days, today included). */
const RANGE_STARTS: Record<string, string> = {
  today: "2026-12-02T00:00:00",
  "7d": "2026-11-26T00:00:00",
  "30d": "2026-11-03T00:00:00",
};

/** Narrows the samples the way the management service does for these query parameters. */
const answerSearch = (
  params: URLSearchParams,
  records: Sample[] = SAMPLES,
): Sample[] => {
  const keyword = (params.get("q") ?? "").toLowerCase();
  const range = params.get("range");
  return records.filter(
    (record) =>
      (!params.get("category") || record.category === params.get("category")) &&
      (!params.get("workspace") ||
        record.workspaceName === params.get("workspace")) &&
      (!params.get("result") || record.result === params.get("result")) &&
      (!range || record.occurredAt >= local(RANGE_STARTS[range])) &&
      (!keyword ||
        [
          record.actor,
          record.actorAccount,
          record.target,
          record.detail,
          record.action.zh,
          record.action.en,
        ].some((field) => field?.toLowerCase().includes(keyword))),
  );
};

/** The management service as `principal` finds it; the audit log answers platform admins only, as the service does. */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA = ZHANG_WEI,
  records: Sample[] = SAMPLES,
) => {
  const searches: URLSearchParams[] = [];
  const exports: URLSearchParams[] = [];
  const spy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": {
      status: 200,
      body: [RD, CS, RISK].map((name) => ({ name })),
    },
    [RECORDS]: (_init, url) => {
      searches.push(url.searchParams);
      return principal.platformRole === "PLATFORM_ADMIN"
        ? {
            status: 200,
            body: {
              records: answerSearch(url.searchParams, records),
              retentionDays: 180,
            },
          }
        : { status: 403, body: { code: "PLATFORM_ADMIN_ONLY" } };
    },
    [EXPORT]: (_init, url) => {
      exports.push(url.searchParams);
      return principal.platformRole === "PLATFORM_ADMIN"
        ? {
            status: 200,
            text: csvOf(answerSearch(url.searchParams, records)),
            headers: {
              "Content-Type": "text/csv;charset=UTF-8",
              "Content-Disposition":
                'attachment; filename="audit-log-20261202-100000.csv"',
            },
          }
        : { status: 403, body: { code: "PLATFORM_ADMIN_ONLY" } };
    },
  });
  return { spy, searches, exports };
};

/** The file the service sends for these records: a header and a row per record, last column the record ID. */
const csvOf = (records: ReturnType<typeof answerSearch>) =>
  [
    "时间,操作人,类别,操作,对象,工作区,详情,来源 IP,结果,记录编号",
    ...records.map((record) =>
      [
        record.occurredAt,
        record.actor,
        record.category,
        record.action.zh,
        record.target ?? "",
        record.workspaceName ?? "",
        record.detail ?? "",
        record.sourceIp ?? "",
        record.result,
        record.recordCode,
      ].join(","),
    ),
  ].join("\r\n") + "\r\n";

type Download = { file: string; content: string };

/** Watches the browser's download: the file name and content of each link clicked to save a file. */
const watchDownloads = () => {
  const downloads: Download[] = [];
  const blobs = new Map<string, Blob>();
  let next = 0;
  vi.stubGlobal(
    "URL",
    Object.assign(URL, {
      createObjectURL: vi.fn((blob: Blob) => {
        const href = `blob:http://localhost/${++next}`;
        blobs.set(href, blob);
        return href;
      }),
      revokeObjectURL: vi.fn(),
    }),
  );
  const pending: Promise<void>[] = [];
  vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (
    this: HTMLAnchorElement,
  ) {
    const blob = blobs.get(this.href);
    if (blob)
      pending.push(
        blob.text().then((content) => {
          downloads.push({ file: this.download, content });
        }),
      );
  });
  return {
    downloads: async () => {
      await Promise.all(pending);
      return downloads;
    },
  };
};

/** The record IDs a downloaded CSV file holds, in its order. */
const recordIdsIn = (content: string) =>
  content
    .replace(/^\uFEFF/, "")
    .trim()
    .split("\r\n")
    .slice(1)
    .map((line) => line.split(",").at(-1));

const auditTable = async () => within(await screen.findByRole("table"));

/** The text of each cell of each body row. */
const rowsOf = async () => {
  const table = await auditTable();
  return table
    .getAllByRole("row")
    .slice(1)
    .map((row) =>
      within(row)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    );
};

/** The action column of each row. */
const actionsShown = async () => (await rowsOf()).map((cells) => cells[3]);

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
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

describe("US-AUD-02 AC-1: the list, newest first", () => {
  it("张伟 opens 审计日志 from the admin console and sees every record newest first in eight columns, read-only, kept 180 days", async () => {
    managementService();
    await openInBrowser("/admin/overview");

    fireEvent.click(
      within(
        await screen.findByRole("navigation", { name: "管理后台" }),
      ).getByRole("link", { name: "审计日志" }),
    );

    await waitFor(() => expect(window.location.pathname).toBe("/admin/audit"));
    expect(
      await screen.findByRole("heading", { name: "审计日志" }),
    ).toBeInTheDocument();
    expect(
      await screen.findByText(
        "记录谁在什么时间对什么做了什么操作，只可查看和导出，不可修改或删除。当前保留 180 天。",
      ),
    ).toBeInTheDocument();
    const table = await auditTable();
    expect(
      table.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "时间",
      "操作人",
      "类别",
      "操作",
      "对象",
      "工作区",
      "来源 IP",
      "结果",
    ]);
    await waitFor(async () => expect(await rowsOf()).toHaveLength(7));
    const rows = await rowsOf();
    expect(rows[0]).toEqual([
      "2026-12-02 09:40:02",
      "李娜",
      "服务账号与 Key",
      "申请服务账号",
      "rag-search-prompts",
      RD,
      "10.20.3.24",
      "成功",
    ]);
    expect(rows[2]).toEqual([
      "2026-12-01 16:02:13",
      "吴强",
      "登录认证",
      "登录失败",
      "—",
      "—",
      "10.20.7.31",
      "失败",
    ]);
    expect(rows.map((cells) => cells[0])).toEqual(
      rows
        .map((cells) => cells[0] as string)
        .sort()
        .reverse(),
    );
    expect(rows[6][2]).toBe("平台设置");
    expect(screen.getByText("共 7 条")).toBeInTheDocument();
  });
});

/** 张伟 on the audit log with all seven samples shown. */
const zhangWeiOpensTheAuditLog = async () => {
  const service = managementService();
  await openInBrowser("/admin/audit");
  await waitFor(async () => expect(await rowsOf()).toHaveLength(7));
  return service;
};

const pick = (filter: string, option: string) => {
  const select = screen.getByRole("combobox", { name: filter });
  const value = within(select)
    .getAllByRole("option")
    .find((candidate) => candidate.textContent === option);
  expect(value, `${filter} has ${option}`).toBeDefined();
  fireEvent.change(select, {
    target: { value: (value as HTMLOptionElement).value },
  });
};

const searchFor = (keyword: string) =>
  fireEvent.change(screen.getByPlaceholderText("搜索操作人、对象或操作"), {
    target: { value: keyword },
  });

describe("US-AUD-02 AC-2: one condition at a time", () => {
  it.each([
    ["类别", "工作区", ["创建工作区"]],
    ["工作区", CS, ["修改成员角色"]],
    ["结果", "失败", ["登录失败", "API Key 请求被拒绝"]],
  ])(
    "张伟 sets %s to 「%s」 and only %j is left",
    async (filter, value, left) => {
      await zhangWeiOpensTheAuditLog();

      pick(filter, value);

      await waitFor(async () => expect(await actionsShown()).toEqual(left));
    },
  );

  it("张伟 searches 「评测员」 and only 「创建自定义角色 评测员」 is left; the search goes to the service", async () => {
    const { searches } = await zhangWeiOpensTheAuditLog();

    searchFor("评测员");

    await waitFor(async () =>
      expect(await actionsShown()).toEqual(["创建自定义角色"]),
    );
    expect(searches.at(-1)?.get("q")).toBe("评测员");
    expect((await rowsOf())[0][4]).toBe("评测员");
  });

  it("the filters offer every category, every workspace and both results", async () => {
    await zhangWeiOpensTheAuditLog();

    const options = (filter: string) =>
      within(screen.getByRole("combobox", { name: filter }))
        .getAllByRole("option")
        .map((option) => option.textContent);
    expect(options("类别")).toEqual([
      "全部类别",
      "登录认证",
      "成员与角色",
      "服务账号与 Key",
      "工作区",
      "平台设置",
      "数据操作",
    ]);
    await waitFor(() =>
      expect(options("工作区")).toEqual(["全部工作区", RD, CS, RISK]),
    );
    expect(options("结果")).toEqual(["全部结果", "成功", "失败"]);
    expect(options("时间范围")).toEqual(["最近 30 天", "最近 7 天", "今天"]);
  });
});

describe("US-AUD-02 AC-3: conditions together, with the count", () => {
  it("张伟 sets 类别 to 登录认证 and 结果 to 失败: two records, 「共 2 条」", async () => {
    const { searches } = await zhangWeiOpensTheAuditLog();

    pick("类别", "登录认证");
    pick("结果", "失败");

    await waitFor(async () =>
      expect(await actionsShown()).toEqual(["登录失败", "API Key 请求被拒绝"]),
    );
    expect(screen.getByText("共 2 条")).toBeInTheDocument();
    expect(searches.at(-1)?.get("category")).toBe("AUTH");
    expect(searches.at(-1)?.get("result")).toBe("FAILURE");
  });
});

describe("US-AUD-02 AC-4: the time range", () => {
  it("opens on the last 30 days, counted in the browser's time zone", async () => {
    const { searches } = await zhangWeiOpensTheAuditLog();

    expect(
      screen.getByRole("combobox", { name: "时间范围" }),
    ).toHaveDisplayValue("最近 30 天");
    expect(searches.at(-1)?.get("range")).toBe("30d");
    expect(searches.at(-1)?.get("zone")).toBe(
      Intl.DateTimeFormat().resolvedOptions().timeZone,
    );
  });

  it.each([
    ["今天", "today", ["2026-12-02"]],
    [
      "最近 7 天",
      "7d",
      ["2026-12-02", "2026-12-01", "2026-12-01", "2026-12-01"],
    ],
    [
      "最近 30 天",
      "30d",
      [
        "2026-12-02",
        "2026-12-01",
        "2026-12-01",
        "2026-12-01",
        "2026-11-22",
        "2026-11-20",
        "2026-11-18",
      ],
    ],
  ])(
    "张伟 sets the range to 「%s」 and only those days' records are left",
    async (range, code, days) => {
      const { searches } = await zhangWeiOpensTheAuditLog();

      pick("时间范围", "今天");
      pick("时间范围", range);

      await waitFor(async () =>
        expect((await rowsOf()).map((cells) => cells[0]?.slice(0, 10))).toEqual(
          days,
        ),
      );
      expect(searches.at(-1)?.get("range")).toBe(code);
    },
  );
});

describe("US-AUD-02 AC-6: nothing matches", () => {
  it("张伟 searches 「不存在的关键字」 and the list says 「没有符合条件的记录」, 「共 0 条」", async () => {
    await zhangWeiOpensTheAuditLog();

    searchFor("不存在的关键字");

    expect(await screen.findByText("没有符合条件的记录")).toBeInTheDocument();
    expect(screen.getByText("共 0 条")).toBeInTheDocument();
  });
});

/** The label / value pairs of the open detail dialog. */
const detailOf = async () => {
  const dialog = await screen.findByRole("dialog");
  return Object.fromEntries(
    within(dialog)
      .getAllByRole("row")
      .map((row) => [
        within(row).getByRole("rowheader").textContent,
        within(row).getByRole("cell").textContent,
      ]),
  );
};

const rowOf = async (action: string) =>
  (await auditTable())
    .getAllByRole("row")
    .find((row) => within(row).queryByText(action) !== null) as HTMLElement;

describe("US-AUD-02 AC-5: one record's details", () => {
  it("张伟 clicks 「修改成员角色 陈静」 and the dialog shows its ten fields, then 完成 closes it", async () => {
    await zhangWeiOpensTheAuditLog();

    fireEvent.click(await rowOf("修改成员角色"));

    expect(
      await screen.findByRole("dialog", { name: "审计记录详情" }),
    ).toBeInTheDocument();
    expect(await detailOf()).toEqual({
      时间: "2026-12-01 17:20:41",
      操作人: "周婷（zhou.ting）",
      类别: "成员与角色",
      操作: "修改成员角色",
      对象: "陈静（chen.jing）",
      工作区: CS,
      详情: "只读 → 标注",
      "来源 IP": "10.20.5.12",
      结果: "成功",
      记录编号: "AUD-106",
    });

    fireEvent.click(screen.getByRole("button", { name: "完成" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("a service account's record names it once, and what is missing shows 「—」", async () => {
    await zhangWeiOpensTheAuditLog();

    fireEvent.click(await rowOf("API Key 请求被拒绝"));

    expect(await detailOf()).toMatchObject({
      操作人: "ci-regression-eval",
      对象: "—",
      工作区: RD,
      结果: "失败",
      记录编号: "AUD-104",
    });
  });
});

describe("US-AUD-02 AC-7: platform admins only", () => {
  it("李娜 opening /admin/audit is sent to her workspace and the audit records are never asked for", async () => {
    const { spy, searches } = managementService(LI_NA);
    await openInBrowser("/admin/audit");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("heading", { name: "审计日志" })).toBeNull();
    expect(searches).toHaveLength(0);
    expect(
      spy.mock.calls.filter(
        ([input]) =>
          new URL(String(input), "http://localhost").pathname === RECORDS,
      ),
    ).toHaveLength(0);
  });
});

describe("US-AUD-02 rule 8: Chinese and English", () => {
  it("in English every word of the page and the dialog switches; names typed by people stay as they are", async () => {
    await zhangWeiOpensTheAuditLog();

    switchTo("en");

    expect(
      await screen.findByRole("heading", { name: "Audit log" }),
    ).toBeInTheDocument();
    expect(
      within(
        screen.getByRole("navigation", { name: "Admin console" }),
      ).getByRole("link", { name: "Audit log" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Records who did what, to what, and when. Read and export only; entries cannot be changed or deleted. Kept for 180 days.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByPlaceholderText("Search actor, target, or action"),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("combobox", { name: "Category" }),
    ).toHaveDisplayValue("All categories");
    expect(
      screen.getByRole("combobox", { name: "Workspace" }),
    ).toHaveDisplayValue("All workspaces");
    expect(screen.getByRole("combobox", { name: "Result" })).toHaveDisplayValue(
      "All results",
    );
    expect(
      screen.getByRole("combobox", { name: "Time range" }),
    ).toHaveDisplayValue("Last 30 days");
    expect(screen.getByText("7 records")).toBeInTheDocument();
    const table = await auditTable();
    expect(
      table.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "Time",
      "Actor",
      "Category",
      "Action",
      "Target",
      "Workspace",
      "Source IP",
      "Result",
    ]);
    const rows = await rowsOf();
    expect(rows[1].slice(1, 6)).toEqual([
      "周婷",
      "Members & roles",
      "Changed member role",
      "陈静（chen.jing）",
      CS,
    ]);
    expect(rows[4].slice(2, 5)).toEqual([
      "Members & roles",
      "Created custom role",
      "评测员",
    ]);
    expect(rows[2][7]).toBe("Failed");
    expect(rows[0][7]).toBe("OK");

    fireEvent.click(await rowOf("Changed member role"));
    expect(
      await screen.findByRole("dialog", { name: "Audit record" }),
    ).toBeInTheDocument();
    expect(Object.keys(await detailOf())).toEqual([
      "Time",
      "Actor",
      "Category",
      "Action",
      "Target",
      "Workspace",
      "Details",
      "Source IP",
      "Result",
      "Record ID",
    ]);
    expect(screen.getByRole("button", { name: "Done" })).toBeInTheDocument();
  });

  it("in English, nothing matching says 「No matching records」 and 「0 records」", async () => {
    await zhangWeiOpensTheAuditLog();
    switchTo("en");

    fireEvent.change(
      screen.getByPlaceholderText("Search actor, target, or action"),
      { target: { value: "不存在的关键字" } },
    );

    expect(await screen.findByText("No matching records")).toBeInTheDocument();
    expect(screen.getByText("0 records")).toBeInTheDocument();
  });
});

describe("US-AUD-03 AC-1: exporting what the filters show", () => {
  it("张伟 filters 失败 and clicks 导出 CSV: the file holds the two listed records and 「已按当前筛选条件导出 CSV」 shows", async () => {
    const { exports } = await zhangWeiOpensTheAuditLog();
    const browser = watchDownloads();
    pick("结果", "失败");
    await waitFor(async () => expect(await rowsOf()).toHaveLength(2));

    fireEvent.click(screen.getByRole("button", { name: "导出 CSV" }));

    expect(
      await screen.findByText("已按当前筛选条件导出 CSV"),
    ).toBeInTheDocument();
    expect(exports).toHaveLength(1);
    expect(exports[0].get("result")).toBe("FAILURE");
    expect(exports[0].get("range")).toBe("30d");
    expect(exports[0].get("zone")).toBe(
      Intl.DateTimeFormat().resolvedOptions().timeZone,
    );
    expect(exports[0].get("lang")).toBe("zh");
    const downloads = await browser.downloads();
    expect(downloads).toHaveLength(1);
    expect(downloads[0].file).toBe("audit-log-20261202-100000.csv");
    expect(downloads[0].content.split("\r\n")[0]).toBe(
      "时间,操作人,类别,操作,对象,工作区,详情,来源 IP,结果,记录编号",
    );
    expect(recordIdsIn(downloads[0].content)).toEqual(["AUD-105", "AUD-104"]);
    expect(URL.revokeObjectURL).toHaveBeenCalled();
  });
});

describe("US-AUD-03 AC-2: exporting without filters", () => {
  it("with no filter over the last 30 days, the file holds as many records as 「共 N 条」 says", async () => {
    const { exports } = await zhangWeiOpensTheAuditLog();
    const browser = watchDownloads();

    fireEvent.click(screen.getByRole("button", { name: "导出 CSV" }));

    await screen.findByText("已按当前筛选条件导出 CSV");
    expect([...exports[0].keys()].sort()).toEqual(["lang", "range", "zone"]);
    expect(exports[0].get("range")).toBe("30d");
    const [download] = await browser.downloads();
    expect(screen.getByText("共 7 条")).toBeInTheDocument();
    expect(recordIdsIn(download.content)).toHaveLength(7);
  });
});

describe("US-AUD-03: the export in English (rule 8)", () => {
  it("the button reads 「Export CSV」, the file is asked for in English and the toast says so", async () => {
    const { exports } = await zhangWeiOpensTheAuditLog();
    watchDownloads();
    switchTo("en");

    fireEvent.click(await screen.findByRole("button", { name: "Export CSV" }));

    expect(
      await screen.findByText("Exported CSV for the current filters"),
    ).toBeInTheDocument();
    expect(exports[0].get("lang")).toBe("en");
  });
});

describe("US-AUD-05 AC-6: narrowing to data operations", () => {
  const zhangWeiOpensTheLogWithDataOperations = async () => {
    const service = managementService(ZHANG_WEI, [
      ...DATA_OPERATIONS,
      ...SAMPLES,
    ]);
    await openInBrowser("/admin/audit");
    await waitFor(async () => expect(await rowsOf()).toHaveLength(11));
    return service;
  };

  it("张伟 sets 类别 to 数据操作 and only the four deletions are left, each with who, where and how it went", async () => {
    const { searches } = await zhangWeiOpensTheLogWithDataOperations();

    pick("类别", "数据操作");

    await waitFor(async () => expect(await rowsOf()).toHaveLength(4));
    expect(searches.at(-1)?.get("category")).toBe("DATA");
    expect((await rowsOf()).map((cells) => cells.slice(1, 6))).toEqual([
      ["刘洋", "数据操作", "删除 trace", "—", RD],
      ["ci-regression-eval", "数据操作", "删除 trace", "—", RD],
      ["李娜", "数据操作", "删除项目", "—", RD],
      ["王磊", "数据操作", "删除 trace", "—", RD],
    ]);
    expect((await rowsOf()).map((cells) => cells[7])).toEqual([
      "失败",
      "成功",
      "成功",
      "成功",
    ]);
    expect(screen.getByText("共 4 条")).toBeInTheDocument();

    fireEvent.click(await rowOf("王磊"));
    expect(await detailOf()).toMatchObject({
      操作人: "王磊（wang.lei）",
      类别: "数据操作",
      操作: "删除 trace",
      工作区: RD,
      详情: "路径：/v1/private/traces/delete",
      结果: "成功",
      记录编号: "AUD-108",
    });
  });

  it("in English the category reads 「Data operations」 and the deletions 「Deleted traces」 and 「Deleted project」", async () => {
    await zhangWeiOpensTheLogWithDataOperations();
    switchTo("en");

    pick("Category", "Data operations");

    await waitFor(async () => expect(await rowsOf()).toHaveLength(4));
    expect((await rowsOf()).map((cells) => cells.slice(2, 4))).toEqual([
      ["Data operations", "Deleted traces"],
      ["Data operations", "Deleted traces"],
      ["Data operations", "Deleted project"],
      ["Data operations", "Deleted traces"],
    ]);
    expect((await rowsOf()).map((cells) => cells[7])).toEqual([
      "Failed",
      "OK",
      "OK",
      "OK",
    ]);
    fireEvent.click(await rowOf("Deleted project"));
    expect(await detailOf()).toMatchObject({
      Category: "Data operations",
      Action: "Deleted project",
      Details: "路径：/v1/private/projects/0193a1c2",
    });
  });
});
