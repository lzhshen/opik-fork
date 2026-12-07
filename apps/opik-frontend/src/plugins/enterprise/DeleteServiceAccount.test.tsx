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
  ZHANG_WEI,
  ZHOU_TING,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const ALL_SERVICE_ACCOUNTS = "/enterprise-api/service-accounts";
const CI_REGRESSION = "sa-ci-regression-eval";
const ONLINE_ASSISTANT = "sa-online-assistant-feedback";

/** Every service account of fixtures.md, the way the management service keeps them. */
const seededServiceAccounts = () => [
  ...RD_SERVICE_ACCOUNTS.map((account) => ({ ...account })),
  {
    id: ONLINE_ASSISTANT,
    name: "online-assistant-feedback",
    workspaceName: CS,
    roleId: "write",
    roleName: "Write",
    purpose: "在线助手把用户的点赞 / 点踩回写为反馈分数",
    keyCount: 1,
    lastUsedAt: null,
    status: "ACTIVE",
    requestedByAccount: "zhou.ting",
    requestedByName: "周婷",
  },
];

type ServiceAccountRow = ReturnType<typeof seededServiceAccounts>[number];
type Reply = { status: number; body?: unknown };

/**
 * The management service holding `accounts` for whoever is signed in: 李娜 manages rd-agent-platform, 周婷 manages
 * cs-chatbot, 张伟 is the platform admin. Deleting answers as the service would: a service account in effect is gone,
 * one waiting for approval is refused with 409.
 */
const managementService = (
  principal: typeof LI_NA | typeof ZHANG_WEI | typeof ZHOU_TING,
  accounts: ServiceAccountRow[] = seededServiceAccounts(),
) => {
  const workspace = principal === ZHOU_TING ? CS : RD;
  const deleteOne =
    (account: ServiceAccountRow) =>
    (init?: RequestInit): Reply => {
      if (init?.method !== "POST") return { status: 404 };
      if (!accounts.includes(account)) return { status: 404 };
      if (account.status !== "ACTIVE")
        return { status: 409, body: { code: "SERVICE_ACCOUNT_NOT_ACTIVE" } };
      accounts.splice(accounts.indexOf(account), 1);
      return { status: 204 };
    };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(workspace),
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${workspace}/members`]: {
      status: 200,
      body: workspace === RD ? RD_MEMBERS : [],
    },
    [`/enterprise-api/workspaces/${workspace}/service-accounts`]: () => ({
      status: 200,
      body: accounts.filter((account) => account.workspaceName === workspace),
    }),
    [ALL_SERVICE_ACCOUNTS]: () =>
      principal.platformRole === "PLATFORM_ADMIN"
        ? { status: 200, body: accounts }
        : { status: 403 },
    ...Object.fromEntries(
      accounts.flatMap((account) => [
        [
          `/enterprise-api/workspaces/${account.workspaceName}/service-accounts/${account.id}/delete`,
          deleteOne(account),
        ],
        [`${ALL_SERVICE_ACCOUNTS}/${account.id}/delete`, deleteOne(account)],
      ]),
    ),
  });
  return { fetchSpy, accounts };
};

const deletions = (spy: ReturnType<typeof fakeEnterpriseApi>) =>
  spy.mock.calls.filter(([input]) =>
    new URL(String(input), "http://localhost").pathname.endsWith("/delete"),
  );

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const openServiceAccounts = async (workspace: string, tab: RegExp) => {
  await openInBrowser(`/${workspace}/access`);
  fireEvent.click(await screen.findByRole("tab", { name: tab }));
};

const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td" })).closest(
    "tr",
  ) as HTMLElement;

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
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

describe("US-SA-05 AC-1: deleting says what happens first", () => {
  it("李娜 clicking 删除 on ci-regression-eval is told its 2 keys stop working; 取消 sends nothing", async () => {
    const { fetchSpy } = managementService(LI_NA);
    await openServiceAccounts(RD, /服务账号/);

    const ci = await rowOf("ci-regression-eval");
    fireEvent.click(within(ci).getByRole("button", { name: "删除" }));

    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByRole("heading", { name: "删除服务账号" }),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        (_, element) =>
          element?.tagName === "P" &&
          element.textContent ===
            "确定删除 ci-regression-eval 吗？它的 2 把 Key 会立即失效。",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText("ci-regression-eval", { selector: "b" }),
    ).toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole("button", { name: "取消" }));

    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(await rowOf("ci-regression-eval")).toBeInTheDocument();
    expect(deletions(fetchSpy)).toHaveLength(0);
  });
});
