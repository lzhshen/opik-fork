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

/** The management service as `principal` finds it; the settings answer platform admins only, as the service does. */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA = ZHANG_WEI,
  settings: typeof IDENTITY_SETTINGS = IDENTITY_SETTINGS,
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [SETTINGS]: (init) =>
      (init?.method ?? "GET") !== "GET"
        ? { status: 405 }
        : principal.platformRole === "PLATFORM_ADMIN"
          ? { status: 200, body: settings }
          : { status: 403, body: { code: "PLATFORM_ADMIN_ONLY" } },
  });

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
