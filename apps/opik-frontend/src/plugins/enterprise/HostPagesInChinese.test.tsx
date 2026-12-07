import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import {
  MockInstance,
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import {
  WANG_LEI,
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
const SUPPORT_AGENT = { id: "p-support-agent", name: "support-agent" };

/** A trace of support-agent whose input happens to contain a glossary word. */
const TRACE = {
  id: "t-how-to-create",
  project_id: SUPPORT_AGENT.id,
  name: "chat",
  input: { input: "Projects 怎么建" },
  output: { output: "点击右上角的新建项目" },
  start_time: "2026-11-20T09:00:00Z",
  end_time: "2026-11-20T09:00:01Z",
  last_updated_at: "2026-11-20T09:00:01Z",
  tags: [],
  feedback_scores: [],
};

/** A trace whose whole input is a glossary word: still the person's data. */
const ONE_WORD_TRACE = {
  ...TRACE,
  id: "t-one-word",
  input: { input: "Projects" },
  output: { output: "Logs" },
};

/** What Opik's backend holds: rd-agent-platform's project support-agent and its traces. */
const opikAnswers = (url: string): unknown => {
  if (url === "/v1/private/traces/") {
    return { content: [TRACE, ONE_WORD_TRACE], total: 2, page: 1, size: 10 };
  }
  if (url.endsWith(`/projects/${SUPPORT_AGENT.id}`)) return SUPPORT_AGENT;
  if (url.endsWith("/projects/stats")) return { content: [] };
  if (url.endsWith("/projects/")) {
    return { content: [SUPPORT_AGENT], total: 1, page: 1, size: 10 };
  }
  return undefined;
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, undefined, opikAnswers);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
  // 王磊 is a member of rd-agent-platform with the Write role; his language is the default, Chinese.
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: WANG_LEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]: myPermissions("Write"),
  });
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

describe("EN-06 AC-1: Opik's own menu and titles are Chinese in the Chinese UI", () => {
  it("王磊 entering support-agent sees 日志、提示词库、数据集、实验、标注队列 and the Logs page titled 日志", async () => {
    await openInBrowser(`/${RD}/projects/${SUPPORT_AGENT.id}/logs`);

    const menu = within(await screen.findByRole("navigation", { name: "项目" }))
      .getAllByRole("link")
      .map((link) => link.textContent);
    expect(menu).toEqual(
      expect.arrayContaining([
        "日志",
        "提示词库",
        "数据集",
        "实验",
        "标注队列",
      ]),
    );
    expect(
      await screen.findByRole("heading", { level: 1, name: "日志" }),
    ).toBeInTheDocument();
  });
});

describe("EN-06 AC-2: buttons and column headers on Opik's own pages are Chinese", () => {
  it("王磊 opening 项目 sees the button 新建项目 and the headers 名称 and 最近更新", async () => {
    await openInBrowser(`/${RD}/projects`);

    expect(
      await screen.findByRole("heading", { level: 1, name: "项目" }),
    ).toBeInTheDocument();
    expect(
      await screen.findByRole("button", { name: "新建项目" }),
    ).toBeInTheDocument();
    expect(
      await screen.findByRole("columnheader", { name: /名称/ }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("columnheader", { name: /最近更新/ }),
    ).toBeInTheDocument();
  });
});

/**
 * What the page logged as errors. React's "not wrapped in act(...)" warning is left out: Opik's own Logs page logs it
 * in this test environment in English too (its queries settle outside act), and a browser never shows it.
 */
const errorsLogged = (consoleError: MockInstance<typeof console.error>) =>
  consoleError.mock.calls.filter(
    ([message]) => !String(message).includes("not wrapped in act(...)"),
  );

/** Switches the language from the avatar menu in Opik's top bar. */
const switchLanguage = async (menuLabel: string, item: RegExp) => {
  fireEvent.keyDown(screen.getByRole("button", { name: menuLabel }), {
    key: "Enter",
  });
  fireEvent.click(await screen.findByRole("menuitem", { name: item }));
};

describe("EN-06 AC-3: switching to English brings the original words back", () => {
  it("王磊 switching to English in the avatar menu sees Projects and Create project, and 项目 / 新建项目 again in Chinese", async () => {
    await openInBrowser(`/${RD}/projects`);
    await screen.findByRole("button", { name: "新建项目" });

    await switchLanguage("打开用户菜单", /语言/);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Projects" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Create project" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "新建项目" }),
    ).not.toBeInTheDocument();

    await switchLanguage("Open user menu", /Language/);

    expect(
      await screen.findByRole("heading", { level: 1, name: "项目" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "新建项目" }),
    ).toBeInTheDocument();
  });
});

describe("EN-06 AC-4: words missing from the glossary stay in English", () => {
  it("王磊's Logs page in Chinese keeps Traces and Spans in English, still switches between them, and logs no error", async () => {
    const consoleError = vi.spyOn(console, "error");
    await openInBrowser(`/${RD}/projects/${SUPPORT_AGENT.id}/logs`);

    await screen.findByRole("heading", { level: 1, name: "日志" });
    expect(
      await screen.findByRole("radio", { name: "会话" }),
    ).toBeInTheDocument();
    const spans = screen.getByRole("radio", { name: "Spans" });
    expect(screen.getByRole("radio", { name: "Traces" })).toBeInTheDocument();

    fireEvent.click(spans);

    await waitFor(() =>
      expect(screen.getByRole("radio", { name: "Spans" })).toHaveAttribute(
        "data-state",
        "on",
      ),
    );
    expect(errorsLogged(consoleError)).toEqual([]);
  });

  it("王磊's Projects page in Chinese still searches by name, and logs no error", async () => {
    const consoleError = vi.spyOn(console, "error");
    await openInBrowser(`/${RD}/projects`);

    fireEvent.change(await screen.findByPlaceholderText("按名称搜索"), {
      target: { value: "support" },
    });

    await waitFor(() =>
      expect(new URLSearchParams(window.location.search).get("search")).toBe(
        "support",
      ),
    );
    expect(errorsLogged(consoleError)).toEqual([]);
  });
});

describe("EN-06 AC-5: people's data is never translated", () => {
  it("王磊 sees the project support-agent under the Chinese headers, its name unchanged", async () => {
    await openInBrowser(`/${RD}/projects`);

    await screen.findByRole("columnheader", { name: /名称/ });
    expect(await screen.findByText(SUPPORT_AGENT.name)).toBeInTheDocument();
  });

  it("王磊 sees the trace input 「Projects 怎么建」 (and one that is just Projects) word for word on the Chinese Logs page", async () => {
    await openInBrowser(
      `/${RD}/projects/${SUPPORT_AGENT.id}/logs?logsType=traces`,
    );

    await screen.findByRole("heading", { level: 1, name: "日志" });
    expect(
      await screen.findByText("Projects 怎么建", {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.queryByText(/项目 怎么建/)).not.toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Projects" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Logs" })).toBeInTheDocument();
  });
});
