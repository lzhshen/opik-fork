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
 * one waiting for approval is refused with 409; or with `deleteReply` when given.
 */
const managementService = (
  principal: typeof LI_NA | typeof ZHANG_WEI | typeof ZHOU_TING,
  accounts: ServiceAccountRow[] = seededServiceAccounts(),
  deleteReply?: Reply,
) => {
  const workspace = principal === ZHOU_TING ? CS : RD;
  const deleteOne =
    (account: ServiceAccountRow) =>
    (init?: RequestInit): Reply => {
      if (init?.method !== "POST") return { status: 404 };
      if (deleteReply) return deleteReply;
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

describe("US-SA-05 AC-2: once deleted it is gone", () => {
  it("李娜 confirms; 「服务账号已删除」 and ci-regression-eval leaves the list", async () => {
    const { fetchSpy } = managementService(LI_NA);
    await openServiceAccounts(RD, /服务账号/);

    fireEvent.click(
      within(await rowOf("ci-regression-eval")).getByRole("button", {
        name: "删除",
      }),
    );
    fireEvent.click(
      within(await screen.findByRole("dialog")).getByRole("button", {
        name: "删除",
      }),
    );

    expect(await screen.findByText("服务账号已删除")).toBeInTheDocument();
    await waitFor(() =>
      expect(
        screen.queryByText("ci-regression-eval", { selector: "td" }),
      ).not.toBeInTheDocument(),
    );
    expect(await rowOf("support-agent-prod")).toBeInTheDocument();
    const sent = deletions(fetchSpy);
    expect(sent).toHaveLength(1);
    expect(String(sent[0][0])).toContain(
      `/enterprise-api/workspaces/${RD}/service-accounts/${CI_REGRESSION}/delete`,
    );
    expect(sent[0][1]?.method).toBe("POST");
  });
});

describe("US-SA-05 AC-4: an application waiting for approval has no 删除", () => {
  it("李娜 sees only 撤回申请 on rag-search-prompts", async () => {
    managementService(LI_NA);
    await openServiceAccounts(RD, /服务账号/);

    const rag = await rowOf("rag-search-prompts");
    expect(
      within(rag)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["撤回申请"]);
  });

  it("张伟 sees only 审批 on rag-search-prompts in the admin console", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/service-accounts");

    const rag = await rowOf("rag-search-prompts");
    expect(
      within(rag)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["审批"]);
  });
});

describe("US-SA-05 AC-5: the platform admin deletes from the admin console", () => {
  it("张伟 deletes online-assistant-feedback and 周婷 no longer sees it in cs-chatbot", async () => {
    const { fetchSpy, accounts } = managementService(ZHANG_WEI);
    await openInBrowser("/admin/service-accounts");

    fireEvent.click(
      within(await rowOf("online-assistant-feedback")).getByRole("button", {
        name: "删除",
      }),
    );
    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByText(
        (_, element) =>
          element?.tagName === "P" &&
          element.textContent ===
            "确定删除 online-assistant-feedback 吗？它的 1 把 Key 会立即失效。",
      ),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "删除" }));

    expect(await screen.findByText("服务账号已删除")).toBeInTheDocument();
    await waitFor(() =>
      expect(
        screen.queryByText("online-assistant-feedback", { selector: "td" }),
      ).not.toBeInTheDocument(),
    );
    expect(String(deletions(fetchSpy)[0][0])).toContain(
      `${ALL_SERVICE_ACCOUNTS}/${ONLINE_ASSISTANT}/delete`,
    );

    cleanup();
    toast({}).dismiss();
    window.history.replaceState(null, "", "/");
    managementService(ZHOU_TING, accounts);
    await openServiceAccounts(CS, /服务账号/);

    expect(await screen.findByText("还没有服务账号")).toBeInTheDocument();
    expect(
      screen.queryByText("online-assistant-feedback"),
    ).not.toBeInTheDocument();
  });
});

describe("US-SA-05: deleting a service account in English (rule 8)", () => {
  it("shows the button, dialog and toast in English", async () => {
    switchTo("en");
    managementService(LI_NA);
    await openServiceAccounts(RD, /Service accounts/);

    fireEvent.click(
      within(await rowOf("ci-regression-eval")).getByRole("button", {
        name: "Delete",
      }),
    );
    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByRole("heading", { name: "Delete service account" }),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        (_, element) =>
          element?.tagName === "P" &&
          element.textContent ===
            "Delete ci-regression-eval? Its 2 key(s) stop working immediately.",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "Cancel" }),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Delete" }));

    expect(
      await screen.findByText("Service account deleted"),
    ).toBeInTheDocument();
  });
});

describe("US-SA-05: when the service refuses", () => {
  it("says the operation failed and keeps the row", async () => {
    managementService(LI_NA, seededServiceAccounts(), { status: 403 });
    await openServiceAccounts(RD, /服务账号/);

    fireEvent.click(
      within(await rowOf("ci-regression-eval")).getByRole("button", {
        name: "删除",
      }),
    );
    fireEvent.click(
      within(await screen.findByRole("dialog")).getByRole("button", {
        name: "删除",
      }),
    );

    expect(await screen.findByText("操作失败，请稍后重试")).toBeInTheDocument();
    expect(screen.queryByText("服务账号已删除")).not.toBeInTheDocument();
    expect(await rowOf("ci-regression-eval")).toBeInTheDocument();
  });
});
