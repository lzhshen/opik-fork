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
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const SETTINGS = "/enterprise-api/settings/identity";
const RETENTION = "/enterprise-api/settings/audit-retention";
const RECORDS = "/enterprise-api/audit-records";

/** fixtures.md's platform settings: the oidc adapter, the built-in admin account switched on. */
const IDENTITY_SETTINGS = {
  activeAdapter: "oidc",
  availableAdapters: [
    { name: "oidc", implemented: true },
    { name: "local", implemented: true },
    { name: "uass", implemented: false },
  ],
  builtInAdminEnabled: true,
};

/**
 * The management service as `principal` finds it; the settings, the audit retention and the audit log answer platform
 * admins only, as the service does. The retention starts at 180 days and only takes one of the four choices.
 */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA = ZHANG_WEI,
  settings: typeof IDENTITY_SETTINGS = IDENTITY_SETTINGS,
) => {
  const retention = { days: 180, changes: [] as unknown[] };
  const adminOnly = (reply: () => { status: number; body?: unknown }) =>
    principal.platformRole === "PLATFORM_ADMIN"
      ? reply()
      : { status: 403, body: { code: "PLATFORM_ADMIN_ONLY" } };
  const spy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": { status: 200, body: [] },
    [SETTINGS]: (init) =>
      (init?.method ?? "GET") !== "GET"
        ? { status: 405 }
        : adminOnly(() => ({ status: 200, body: settings })),
    [RETENTION]: (init) =>
      adminOnly(() => {
        if ((init?.method ?? "GET") === "PUT") {
          const { retentionDays } = JSON.parse(String(init?.body));
          if (![90, 180, 365, 1095].includes(retentionDays))
            return { status: 400 };
          retention.changes.push(retentionDays);
          retention.days = retentionDays;
        }
        return {
          status: 200,
          body: {
            retentionDays: retention.days,
            options: [90, 180, 365, 1095],
          },
        };
      }),
    [RECORDS]: () =>
      adminOnly(() => ({
        status: 200,
        body: { records: [], retentionDays: retention.days },
      })),
  });
  return Object.assign(spy, { retention });
};

const section = async (name: string) =>
  within(await screen.findByRole("region", { name }));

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

describe("US-SET-01 AC-1: the identity source shown read-only", () => {
  it("张伟 opens 设置 from the admin console and sees the oidc adapter, the available ones and the built-in admin account", async () => {
    managementService();
    await openInBrowser("/admin/overview");

    fireEvent.click(
      within(
        await screen.findByRole("navigation", { name: "管理后台" }),
      ).getByRole("link", { name: "设置" }),
    );

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/settings"),
    );
    expect(
      await screen.findByRole("heading", { name: "设置" }),
    ).toBeInTheDocument();
    const identity = await section("身份源");
    const active = identity.getByRole("row", { name: /当前适配器/ });
    expect(await within(active).findByText("oidc")).toBeInTheDocument();
    expect(
      within(active).getByText("标准 OpenID Connect（开发 / 测试环境）"),
    ).toBeInTheDocument();
    const available = identity.getByRole("row", { name: /可用适配器/ });
    expect(within(available).getByText("oidc")).toBeInTheDocument();
    expect(within(available).getByText("local")).toBeInTheDocument();
    expect(
      within(available).getByText("uass — 企业内部署时实现"),
    ).toBeInTheDocument();
    const builtInAdmin = identity.getByRole("row", { name: /内置管理员账号/ });
    expect(within(builtInAdmin).getByText("已启用")).toBeInTheDocument();
    expect(
      identity.getByText("部署时配置，此处只读展示。"),
    ).toBeInTheDocument();
  });
});

describe("US-SET-01 AC-1: the built-in admin account as deployed", () => {
  it("shows 已关闭 when the deployment switched it off", async () => {
    managementService(ZHANG_WEI, {
      ...IDENTITY_SETTINGS,
      builtInAdminEnabled: false,
    });
    await openInBrowser("/admin/settings");

    const builtInAdmin = (await section("身份源")).getByRole("row", {
      name: /内置管理员账号/,
    });
    expect(await within(builtInAdmin).findByText("已关闭")).toBeInTheDocument();
    expect(within(builtInAdmin).queryByText("已启用")).toBeNull();
  });
});

describe("US-SET-01 AC-2: the identity source cannot be changed here", () => {
  it("the 身份源 section has no editable control and the page sends nothing but reads", async () => {
    const api = managementService();
    await openInBrowser("/admin/settings");

    const identity = await section("身份源");
    expect(
      await identity.findByText("oidc", { selector: "tr:first-child *" }),
    ).toBeInTheDocument();
    const region = screen.getByRole("region", { name: "身份源" });
    expect(region.querySelectorAll("input, select, textarea")).toHaveLength(0);
    for (const role of [
      "textbox",
      "combobox",
      "checkbox",
      "switch",
      "radio",
      "button",
      "link",
    ] as const) {
      expect(identity.queryAllByRole(role)).toHaveLength(0);
    }
    expect(
      api.mock.calls.filter(([, init]) => (init?.method ?? "GET") !== "GET"),
    ).toHaveLength(0);
  });
});

describe("US-SET-01 AC-3: the interface language", () => {
  it("张伟 sees 中文 as the default language and that users can switch to English from the avatar menu", async () => {
    managementService();
    await openInBrowser("/admin/settings");

    const language = await section("界面语言");
    const row = language.getByRole("row", { name: /默认语言/ });
    expect(within(row).getByText("中文")).toBeInTheDocument();
    expect(
      within(row).getByText("用户可在头像菜单里切换为 English"),
    ).toBeInTheDocument();
  });
});

describe("US-SET-01 AC-4: member admission and service accounts are not settings", () => {
  it("the page has no 成员准入 or 服务账号 section; the audit log section comes first (US-AUD-03)", async () => {
    managementService();
    await openInBrowser("/admin/settings");
    await section("身份源");

    const content = screen.getByRole("heading", { name: "设置" })
      .parentElement as HTMLElement;
    const sections = within(content)
      .getAllByRole("region")
      .map((region) => region.getAttribute("aria-labelledby"))
      .map((id) => document.getElementById(id ?? "")?.textContent);
    expect(sections).toEqual(["审计日志", "界面语言", "身份源"]);
    for (const name of ["成员准入", "服务账号"]) {
      expect(screen.queryByRole("region", { name })).toBeNull();
      expect(screen.queryByRole("heading", { name })).toBeNull();
    }
  });
});

describe("US-SET-01 AC-5: only platform admins open the settings", () => {
  it("李娜 opening /admin/settings is sent to her workspace without the settings being asked for", async () => {
    const api = managementService(LI_NA);
    await openInBrowser("/admin/settings");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("heading", { name: "设置" })).toBeNull();
    expect(screen.queryByRole("region", { name: "身份源" })).toBeNull();
    expect(
      api.mock.calls.filter(
        ([input]) =>
          new URL(String(input), "http://localhost").pathname === SETTINGS,
      ),
    ).toHaveLength(0);
  });
});

describe("US-SET-01: the settings page in English (rule 8)", () => {
  it("switching to English shows every label of the page in English", async () => {
    switchTo("en");
    managementService(ZHANG_WEI, {
      ...IDENTITY_SETTINGS,
      builtInAdminEnabled: false,
    });
    await openInBrowser("/admin/settings");

    expect(
      await screen.findByRole("heading", { name: "Settings" }),
    ).toBeInTheDocument();
    expect(
      within(
        screen.getByRole("navigation", { name: "Admin console" }),
      ).getByRole("link", { name: "Settings" }),
    ).toBeInTheDocument();
    const language = await section("Interface language");
    const languageRow = language.getByRole("row", {
      name: /Default language/,
    });
    expect(within(languageRow).getByText("中文")).toBeInTheDocument();
    expect(
      within(languageRow).getByText(
        "Users can switch to English from the avatar menu",
      ),
    ).toBeInTheDocument();
    const identity = await section("Identity source");
    const active = identity.getByRole("row", { name: /Active adapter/ });
    expect(
      await within(active).findByText("standard OpenID Connect (dev / test)"),
    ).toBeInTheDocument();
    const available = identity.getByRole("row", {
      name: /Available adapters/,
    });
    expect(
      within(available).getByText("uass — to be built for production"),
    ).toBeInTheDocument();
    const builtInAdmin = identity.getByRole("row", {
      name: /Built-in administrator account/,
    });
    expect(within(builtInAdmin).getByText("Disabled")).toBeInTheDocument();
    expect(
      identity.getByText(
        "Configured at deployment time, shown here read-only.",
      ),
    ).toBeInTheDocument();
  });
});

const retentionSelect = async (name = "保留期") =>
  (await section(name === "保留期" ? "审计日志" : "Audit log")).getByRole(
    "combobox",
    { name },
  );

describe("US-AUD-03 AC-4: the retention has four choices", () => {
  it("张伟 opens the 保留期 dropdown in 审计日志 and finds 90 天, 180 天, 365 天 and 1095 天, 180 天 chosen", async () => {
    managementService();
    await openInBrowser("/admin/settings");

    const select = await retentionSelect();
    await waitFor(() => expect(select).toHaveDisplayValue("180 天"));
    expect(
      within(select)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["90 天", "180 天", "365 天", "1095 天"]);
  });
});

describe("US-AUD-03 AC-3: changing the retention", () => {
  it("张伟 changes 180 天 to 365 天, and the audit log then says 「当前保留 365 天」", async () => {
    const api = managementService();
    await openInBrowser("/admin/settings");
    const select = await retentionSelect();
    await waitFor(() => expect(select).toHaveDisplayValue("180 天"));

    fireEvent.change(select, { target: { value: "365" } });

    await waitFor(() => expect(api.retention.changes).toEqual([365]));
    const put = api.mock.calls.find(
      ([input, init]) =>
        new URL(String(input), "http://localhost").pathname === RETENTION &&
        init?.method === "PUT",
    );
    expect(JSON.parse(String(put?.[1]?.body))).toEqual({ retentionDays: 365 });
    await waitFor(() => expect(select).toHaveDisplayValue("365 天"));

    fireEvent.click(
      within(screen.getByRole("navigation", { name: "管理后台" })).getByRole(
        "link",
        { name: "审计日志" },
      ),
    );

    expect(
      await screen.findByText(
        "记录谁在什么时间对什么做了什么操作，只可查看和导出，不可修改或删除。当前保留 365 天。",
      ),
    ).toBeInTheDocument();
  });

  it("李娜 opening /admin/settings never asks for nor changes the retention", async () => {
    const api = managementService(LI_NA);
    await openInBrowser("/admin/settings");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("region", { name: "审计日志" })).toBeNull();
    expect(
      api.mock.calls.filter(
        ([input]) =>
          new URL(String(input), "http://localhost").pathname === RETENTION,
      ),
    ).toHaveLength(0);
    expect(api.retention.days).toBe(180);
  });
});

describe("US-AUD-03: the retention in English (rule 8)", () => {
  it("the section reads 「Audit log」 with 「Retention」 and the choices in days", async () => {
    switchTo("en");
    managementService();
    await openInBrowser("/admin/settings");

    const select = await retentionSelect("Retention");
    await waitFor(() => expect(select).toHaveDisplayValue("180 days"));
    expect(
      within(select)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["90 days", "180 days", "365 days", "1095 days"]);
  });
});
