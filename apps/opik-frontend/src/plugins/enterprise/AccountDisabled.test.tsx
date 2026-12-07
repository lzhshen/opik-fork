import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { fetchCurrentPrincipal } from "./api";
import { useLocale } from "./i18n";
import {
  LIU_YANG,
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
const DEACTIVATED = { status: 401, body: { code: "ACCOUNT_DEACTIVATED" } };

let opikRequests: OpikRequest[];
let opikStatus: number;
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  opikStatus = 200;
  restoreOpik = fakeOpikBackend(opikRequests, () => opikStatus);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  unmount();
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

/**
 * 刘洋 as the management service knows him: in rd-agent-platform as Read until `me()` says otherwise. Returns a
 * setter for what `/enterprise-api/auth/me` answers next.
 */
const liuYangInRd = () => {
  let me: { status: number; body?: unknown } = { status: 200, body: LIU_YANG };
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": () => me,
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]: myPermissions("Read"),
    "/enterprise-api/auth/sign-in-options": {
      status: 200,
      body: { builtInAdminEnabled: false },
    },
  });
  return (next: { status: number; body?: unknown }) => {
    me = next;
  };
};

const expectDeactivatedPage = async (title: string, hint: string) => {
  expect(
    await screen.findByRole("heading", { name: title }, { timeout: 3000 }),
  ).toBeInTheDocument();
  expect(screen.getByText(hint)).toBeInTheDocument();
};

describe("US-USR-03 AC-2: 被停用的人登录后看到停用页", () => {
  it("刘洋, sent to /account-disabled by the sign-in, sees 账号已停用 and nothing is asked of Opik", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    await openInBrowser("/account-disabled");

    await expectDeactivatedPage("账号已停用", "请联系平台管理员。");
    expect(window.location.pathname).toBe("/account-disabled");
    expect(
      screen.queryByRole("heading", { name: "登录企业 Opik 平台" }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });

  it("opening a workspace address with a session ended by deactivation lands on the page, not in the workspace", async () => {
    fakeEnterpriseApi({ "/enterprise-api/auth/me": DEACTIVATED });
    await openInBrowser(`/${RD}/projects`);

    await expectDeactivatedPage("账号已停用", "请联系平台管理员。");
    await waitFor(() =>
      expect(window.location.pathname).toBe("/account-disabled"),
    );
    expect(opikRequests).toEqual([]);
  });
});

describe("US-USR-03 AC-3: 已登录的会话立即失效", () => {
  it("刘洋 browsing rd-agent-platform: once deactivated, his next action in Opik is refused and he is on 账号已停用", async () => {
    const meAnswers = liuYangInRd();
    await openInBrowser(`/${RD}/projects`);
    expect(
      await screen.findByRole("heading", { name: "Projects" }),
    ).toBeInTheDocument();

    meAnswers(DEACTIVATED);
    opikStatus = 401;
    fireEvent.change(screen.getByPlaceholderText("Search by name"), {
      target: { value: "agent" },
    });

    await expectDeactivatedPage("账号已停用", "请联系平台管理员。");
    await waitFor(() =>
      expect(window.location.pathname).toBe("/account-disabled"),
    );
    expect(
      screen.queryByRole("heading", { name: "Projects" }),
    ).not.toBeInTheDocument();
  });

  it("the same when the management service is the one to refuse his next request", async () => {
    const meAnswers = liuYangInRd();
    await openInBrowser(`/${RD}/projects`);
    expect(
      await screen.findByRole("heading", { name: "Projects" }),
    ).toBeInTheDocument();

    meAnswers(DEACTIVATED);
    await act(async () => {
      await fetchCurrentPrincipal();
    });

    await expectDeactivatedPage("账号已停用", "请联系平台管理员。");
  });

  it("a session that merely expired still goes back to the login page (US-AUTH-01 AC-6)", async () => {
    const meAnswers = liuYangInRd();
    await openInBrowser(`/${RD}/projects`);
    expect(
      await screen.findByRole("heading", { name: "Projects" }),
    ).toBeInTheDocument();

    meAnswers({ status: 401 });
    opikStatus = 401;
    fireEvent.change(screen.getByPlaceholderText("Search by name"), {
      target: { value: "agent" },
    });

    expect(
      await screen.findByRole(
        "heading",
        { name: "登录企业 Opik 平台" },
        { timeout: 3000 },
      ),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: "账号已停用" }),
    ).not.toBeInTheDocument();
  });
});

describe("US-USR-03: the deactivated page in English (rule 8)", () => {
  it("shows Your account is deactivated and Contact a platform administrator.", async () => {
    fakeEnterpriseApi({ "/enterprise-api/auth/me": { status: 401 } });
    const { result, unmount } = renderHook(() => useLocale());
    act(() => result.current.toggleLocale());
    unmount();
    await openInBrowser("/account-disabled");

    await expectDeactivatedPage(
      "Your account is deactivated",
      "Contact a platform administrator.",
    );
  });
});
