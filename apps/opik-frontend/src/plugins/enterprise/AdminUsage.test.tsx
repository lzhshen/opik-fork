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
  RD_MEMBERS,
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
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";
const DAILY_SPANS = "/enterprise-api/usage/daily-spans";

/** CAP-USAGE's 90 days up to yesterday (2026-12-01) as the stand-in gives them: yesterday 150,976, +8% on the day before. */
const TREND = Array.from({ length: 90 }, (_, i) => {
  const date = new Date(Date.UTC(2026, 11, 1) - (89 - i) * 86_400_000);
  const weekend = [0, 6].includes(date.getUTCDay());
  return {
    date: date.toISOString().slice(0, 10),
    spans: Math.round((90_000 + i * 600) * (weekend ? 0.7 : 1)),
  };
});
TREND[88].spans = 139_793;
TREND[89].spans = 150_976;

const sumOf = (points: typeof TREND) =>
  points.reduce((total, { spans }) => total + spans, 0);

const dailySpans = (days: number) => {
  const points = TREND.slice(-days);
  return {
    available: true,
    days,
    total: sumOf(points),
    yesterday: { spans: 150_976, changePercent: 8 },
    points,
  };
};

/** fixtures.md's usage by workspace over the last 30 days. */
const WORKSPACE_USAGE = {
  available: true,
  workspaces: [
    { workspace: CS, spans: 2_870_112, sharePercent: 71.9 },
    { workspace: RD, spans: 1_102_330, sharePercent: 27.6 },
    { workspace: RISK, spans: 18_930, sharePercent: 0.5 },
  ],
};

const summary = (
  name: string,
  managers: [string, string][],
  memberCount: number,
  serviceAccountCount: number,
) => ({
  name,
  status: "ACTIVE",
  managers: managers.map(([account, personName]) => ({
    account,
    name: personName,
  })),
  memberCount,
  serviceAccountCount,
  createdAt: "2026-11-03T09:00:00Z",
});

/** fixtures.md's three workspaces as the admin console lists them. */
const WORKSPACES = [
  summary(RD, [["li.na", "李娜"]], 3, 2),
  summary(CS, [["zhou.ting", "周婷"]], 3, 1),
  summary(RISK, [["sun.hao", "孙浩"]], 2, 0),
];

/** Opik's number of projects per workspace. */
const PROJECTS = { [RD]: 3, [CS]: 2, [RISK]: 1 };

/** rd-agent-platform's own usage card, as `GET /enterprise-api/usage/workspaces/{name}` answers it. */
const rdUsage = (available: boolean) => ({
  [`/enterprise-api/usage/workspaces/${RD}`]: {
    status: 200,
    body: available
      ? { available: true, workspace: RD, spans: 1_102_330 }
      : { available: false, workspace: RD, spans: null },
  },
});

/** rd-agent-platform as its overview (members' summary) and the admin console's detail describe it. */
const RD_ROUTES = {
  [`/enterprise-api/workspaces/${RD}/summary`]: {
    status: 200,
    body: {
      name: RD,
      createdAt: "2026-11-03T09:00:00Z",
      memberCount: 3,
      managers: [
        { account: "li.na", name: "李娜", department: "研发 · Agent 组" },
      ],
    },
  },
  [`/enterprise-api/workspaces/${RD}`]: {
    status: 200,
    body: {
      name: RD,
      status: "ACTIVE",
      createdAt: "2026-11-03T09:00:00Z",
      memberCount: 3,
      serviceAccountCount: 0,
      managers: RD_MEMBERS.slice(0, 1),
      members: RD_MEMBERS,
      serviceAccounts: [],
    },
  },
  [`/enterprise-api/workspaces/${RD}/members`]: {
    status: 200,
    body: RD_MEMBERS,
  },
  [`/enterprise-api/workspaces/${RD}/service-accounts`]: {
    status: 200,
    body: [],
  },
};

/** 李娜 signed in to rd-agent-platform, which she manages. */
const liNaInRd = ({ usage = true } = {}) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    ...RD_ROUTES,
    ...rdUsage(usage),
  });

/** The value shown on the workspace overview's number card labelled `label`. */
const numberCard = (label: string) =>
  screen.getByRole("group", { name: label }).textContent?.replace(label, "");

/** 张伟 signed in to the management service; `usage` false answers every usage query "not available". */
const managementService = ({ usage = true } = {}) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    ...RD_ROUTES,
    ...rdUsage(usage),
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": { status: 200, body: WORKSPACES },
    "/enterprise-api/workspaces/summary": {
      status: 200,
      body: { activeCount: 3, archivedCount: 0, workspacesWithoutManager: [] },
    },
    "/enterprise-api/users/summary": {
      status: 200,
      body: { totalCount: 9, activeLast7DaysCount: 6 },
    },
    "/enterprise-api/service-accounts/summary": {
      status: 200,
      body: { activeCount: 3, pendingApprovalCount: 1 },
    },
    [DAILY_SPANS]: (_init, url) => {
      const days = Number(url.searchParams.get("days"));
      return {
        status: 200,
        body: usage
          ? dailySpans(days)
          : {
              available: false,
              days,
              total: null,
              yesterday: null,
              points: [],
            },
      };
    },
    "/enterprise-api/usage/workspaces": {
      status: 200,
      body: usage ? WORKSPACE_USAGE : { available: false, workspaces: [] },
    },
  });

const requestedDays = (spy: ReturnType<typeof fakeEnterpriseApi>) =>
  spy.mock.calls
    .map(([input]) => new URL(String(input), "http://localhost"))
    .filter(({ pathname }) => pathname === DAILY_SPANS)
    .map(({ searchParams }) => Number(searchParams.get("days")));

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const region = async (name: string) =>
  within(await screen.findByRole("region", { name }));

/** The data points of the trend chart, each labelled with its day. */
const chartPoints = async (chartName = "每日 span 数趋势") =>
  within(await screen.findByRole("img", { name: chartName })).getAllByLabelText(
    /^\d{4}-\d{2}-\d{2}$/,
  );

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

describe("US-ADM-02 AC-1: switching the trend's range", () => {
  it.each([7, 30, 90])(
    "张伟 picks 近 %i 天 and sees that many days with their total under the title",
    async (days) => {
      const fetchSpy = managementService();
      await openInBrowser("/admin/overview");
      const trend = await region("每日 span 数");

      fireEvent.click(trend.getByRole("button", { name: `近 ${days} 天` }));

      await waitFor(() => expect(requestedDays(fetchSpy)).toContain(days));
      await waitFor(async () => expect(await chartPoints()).toHaveLength(days));
      const points = await chartPoints();
      expect(points[0]).toHaveAccessibleName(TREND[90 - days].date);
      expect(points[days - 1]).toHaveAccessibleName("2026-12-01");
      const total = sumOf(TREND.slice(-days));
      const totalText =
        total >= 10_000
          ? `${(total / 10_000).toLocaleString("en-US", { maximumFractionDigits: 1 })} 万`
          : total.toLocaleString("en-US");
      expect(
        trend.getByText(`近 ${days} 天合计 ${totalText}，全平台`),
      ).toBeInTheDocument();
    },
  );
});

describe("US-ADM-02 AC-2: hovering a day", () => {
  it("张伟 points at 2026-11-28 and a tooltip shows that day and its spans", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    const day = TREND.find(({ date }) => date === "2026-11-28")!;

    const point = (await chartPoints()).find(
      (element) => element.getAttribute("aria-label") === day.date,
    )!;
    fireEvent.mouseEnter(point);

    const tooltip = await screen.findByRole("tooltip");
    expect(tooltip).toHaveTextContent(day.date);
    expect(tooltip).toHaveTextContent(day.spans.toLocaleString("en-US"));

    fireEvent.mouseLeave(point);
    await waitFor(() => expect(screen.queryByRole("tooltip")).toBeNull());
  });
});

describe("US-ADM-02 AC-3: the same data as a table", () => {
  it("张伟 clicks 数据表: a table lists the spans per day newest first and the button reads 收起数据表", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    const trend = await region("每日 span 数");
    fireEvent.click(trend.getByRole("button", { name: "近 7 天" }));
    await waitFor(async () => expect(await chartPoints()).toHaveLength(7));

    fireEvent.click(trend.getByRole("button", { name: "数据表" }));

    const table = trend.getByRole("table");
    const rows = within(table)
      .getAllByRole("row")
      .map((row) =>
        within(row)
          .queryAllByRole("cell")
          .map((cell) => cell.textContent),
      );
    expect(
      within(table)
        .getAllByRole("columnheader")
        .map((th) => th.textContent),
    ).toEqual(["日期", "span 数"]);
    expect(rows.slice(1)).toEqual(
      TREND.slice(-7)
        .reverse()
        .map(({ date, spans }) => [date, spans.toLocaleString("en-US")]),
    );
    const hide = trend.getByRole("button", { name: "收起数据表" });

    fireEvent.click(hide);

    expect(trend.queryByRole("table")).toBeNull();
    expect(trend.getByRole("button", { name: "数据表" })).toBeInTheDocument();
  });
});

describe("US-ADM-02 AC-4: usage by workspace, highest first", () => {
  it("lists cs-chatbot, rd-agent-platform, risk-llm-eval with spans, share, managers, members, projects and service accounts", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    const usage = await region("各工作区用量");
    expect(
      usage.getByText("近 30 日 span 数，从高到低。点工作区名查看详情。"),
    ).toBeInTheDocument();

    await waitFor(() =>
      expect(
        usage
          .getAllByRole("row")
          .slice(1)
          .map((row) =>
            within(row)
              .getAllByRole("cell")
              .map((cell) => cell.textContent),
          ),
      ).toEqual([
        [CS, "287 万", "71.9%", "周婷", "3", "2", "1"],
        [RD, "110.2 万", "27.6%", "李娜", "3", "3", "2"],
        [RISK, "1.9 万", "0.5%", "孙浩", "2", "1", "0"],
      ]),
    );
    expect(
      usage.getAllByRole("columnheader").map((th) => th.textContent),
    ).toEqual([
      "工作区",
      "近 30 日 span 数",
      "占比",
      "管理者",
      "成员",
      "项目",
      "服务账号",
    ]);
  });
});

describe("US-ADM-02 AC-5: from the usage table to a workspace's detail", () => {
  it("张伟 clicks cs-chatbot and lands on its detail page", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    const usage = await region("各工作区用量");

    fireEvent.click(await usage.findByRole("link", { name: CS }));

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/admin/workspaces/${CS}`),
    );
    expect(
      await screen.findByRole("heading", { level: 1, name: CS }),
    ).toBeInTheDocument();
  });
});

describe("US-ADM-02 AC-6: spans yesterday and the workspace cards", () => {
  it("张伟's overview shows 昨日 span 数 150,976 and 较前日 +8%", async () => {
    managementService();
    await openInBrowser("/admin/overview");

    const yesterday = await region("昨日 span 数");
    expect(await yesterday.findByText("150,976")).toBeInTheDocument();
    expect(yesterday.getByText("较前日 +8%")).toBeInTheDocument();
  });

  it("李娜's rd-agent-platform overview shows 近 30 日 span 数 110.2 万", async () => {
    liNaInRd();
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(numberCard("近 30 日 span 数")).toBe("110.2 万"),
    );
  });

  it("张伟's rd-agent-platform detail shows 近 30 日 span 数 110.2 万", async () => {
    managementService();
    await openInBrowser(`/admin/workspaces/${RD}`);

    const tiles = await screen.findByRole("list", { name: "概况" });
    const tile = (await within(tiles).findByText("近 30 日 span 数")).closest(
      "li",
    ) as HTMLElement;
    await waitFor(() => expect(tile).toHaveTextContent("110.2 万"));
  });
});

describe("US-ADM-02 AC-7: usage not available", () => {
  it("the trend, the usage table and the span cards say 暂无数据 while the to-do list and other cards show as usual", async () => {
    managementService({ usage: false });
    await openInBrowser("/admin/overview");

    expect(
      await (await region("每日 span 数")).findByText("暂无数据"),
    ).toBeInTheDocument();
    expect(
      await (await region("各工作区用量")).findByText("暂无数据"),
    ).toBeInTheDocument();
    expect(
      await (await region("昨日 span 数")).findByText("暂无数据"),
    ).toBeInTheDocument();
    expect(screen.queryByRole("img", { name: "每日 span 数趋势" })).toBeNull();
    expect(
      await (await region("待办事项")).findByText("1 个服务账号申请等待审批"),
    ).toBeInTheDocument();
    expect(await (await region("工作区")).findByText("3")).toBeInTheDocument();
    expect(await (await region("用户")).findByText("9")).toBeInTheDocument();
    expect(
      await (await region("服务账号")).findByText("3"),
    ).toBeInTheDocument();
  });

  it("rd-agent-platform's overview and detail show 暂无数据 on the 近 30 日 span 数 card", async () => {
    liNaInRd({ usage: false });
    await openInBrowser(`/${RD}/overview`);
    await waitFor(() =>
      expect(numberCard("近 30 日 span 数")).toBe("暂无数据"),
    );
    expect(numberCard("成员数")).toBe("3");
    cleanup();

    managementService({ usage: false });
    await openInBrowser(`/admin/workspaces/${RD}`);
    const tiles = await screen.findByRole("list", { name: "概况" });
    const tile = (await within(tiles).findByText("近 30 日 span 数")).closest(
      "li",
    ) as HTMLElement;
    await waitFor(() => expect(tile).toHaveTextContent("暂无数据"));
  });
});

describe("US-ADM-02: usage in English (rule 8)", () => {
  it("shows the cards, trend controls, tables and numbers with thousands separators in English", async () => {
    switchTo("en");
    managementService();
    await openInBrowser("/admin/overview");

    const yesterday = await region("Spans yesterday");
    expect(await yesterday.findByText("150,976")).toBeInTheDocument();
    expect(yesterday.getByText("+8% vs. previous day")).toBeInTheDocument();
    const trend = await region("Spans per day");
    fireEvent.click(trend.getByRole("button", { name: "7 days" }));
    await waitFor(async () =>
      expect(await chartPoints("Spans per day")).toHaveLength(7),
    );
    expect(
      trend.getByText(
        `${sumOf(TREND.slice(-7)).toLocaleString("en-US")} in the last 7 days, all workspaces`,
      ),
    ).toBeInTheDocument();
    for (const range of ["30 days", "90 days"]) {
      expect(trend.getByRole("button", { name: range })).toBeInTheDocument();
    }
    fireEvent.click(trend.getByRole("button", { name: "Table" }));
    expect(
      within(trend.getByRole("table"))
        .getAllByRole("columnheader")
        .map((th) => th.textContent),
    ).toEqual(["Date", "Spans"]);
    expect(
      trend.getByRole("button", { name: "Hide table" }),
    ).toBeInTheDocument();

    const usage = await region("Usage by workspace");
    expect(
      usage.getByText(
        "Spans in the last 30 days, highest first. Click a workspace for details.",
      ),
    ).toBeInTheDocument();
    expect(
      usage.getAllByRole("columnheader").map((th) => th.textContent),
    ).toEqual([
      "Workspace",
      "Spans, last 30 days",
      "Share",
      "Managers",
      "Members",
      "Projects",
      "Service accounts",
    ]);
    const rows = usage.getAllByRole("row").slice(1);
    expect(within(rows[0]).getByText("2,870,112")).toBeInTheDocument();
    expect(within(rows[1]).getByText("1,102,330")).toBeInTheDocument();
    // Only the managers' names stay Chinese, as the directory names people.
    for (const section of [yesterday, trend]) {
      expect(section.queryAllByText(/[一-鿿]/)).toEqual([]);
    }
  });

  it("says No data and shows the workspace card in English", async () => {
    switchTo("en");
    managementService({ usage: false });
    await openInBrowser("/admin/overview");

    expect(
      await (await region("Spans per day")).findByText("No data"),
    ).toBeInTheDocument();
    expect(
      await (await region("Usage by workspace")).findByText("No data"),
    ).toBeInTheDocument();
    cleanup();

    managementService();
    await openInBrowser(`/admin/workspaces/${RD}`);
    const tile = (await screen.findByText("Spans, last 30 days")).closest(
      "li",
    ) as HTMLElement;
    await waitFor(() => expect(tile).toHaveTextContent("1,102,330"));
  });
});
