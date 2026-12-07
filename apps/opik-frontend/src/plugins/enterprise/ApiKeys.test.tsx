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

/** The secrets the management service hands out, in turn: `opik_sa_` and 32 hex digits. */
const SECRETS = [
  "opik_sa_9b1d4e7a0c2f4b6d8e1a3c5b7d9f0e2a",
  "opik_sa_e3a85c1f7b2d4e6a8c0b1d3f5a7c9e1b",
];

type Reply = { status: number; body?: unknown };
type Key = {
  id: string;
  prefix: string;
  createdAt: string;
  lastUsedAt: string | null;
};
type Account = (typeof RD_SERVICE_ACCOUNTS)[number];

const key = (prefix: string, createdAt: string): Key => ({
  id: `key-${prefix}`,
  prefix,
  createdAt,
  lastUsedAt: null,
});

/**
 * The management service holding fixtures.md's service accounts and their keys, for whoever is signed in: 李娜
 * (rd-agent-platform's manager), 周婷 (cs-chatbot's manager) or 张伟 (platform admin). Keys are issued, listed and
 * deleted, and service accounts applied for or created, as it would.
 */
const managementService = (
  principal: typeof LI_NA | typeof ZHOU_TING | typeof ZHANG_WEI,
  state = seeded(),
) => {
  const { accounts, keys } = state;
  const secrets = [...SECRETS];
  const isAdmin = principal.platformRole === "PLATFORM_ADMIN";
  const serviceAccountsOf = (workspace: string) =>
    `/enterprise-api/workspaces/${workspace}/service-accounts`;
  const keyRoutes = (
    account: Account,
  ): [string, (init?: RequestInit) => Reply][] => [
    [
      `${serviceAccountsOf(account.workspaceName)}/${account.id}/keys`,
      (init) => {
        const held = keys[account.id];
        if (init?.method !== "POST") return { status: 200, body: held };
        const secret = secrets.shift() as string;
        const issued = key(secret.slice(0, 12), "2026-12-07T09:30:00Z");
        held.push(issued);
        account.keyCount = held.length;
        return { status: 201, body: { ...issued, secret } };
      },
    ],
    // The keys it holds, and those it may be issued.
    ...[
      ...keys[account.id].map((held) => held.id),
      ...SECRETS.map((secret) => key(secret.slice(0, 12), "").id),
    ].map((keyId): [string, (init?: RequestInit) => Reply] => [
      `${serviceAccountsOf(account.workspaceName)}/${account.id}/keys/${keyId}`,
      (init) => {
        const held = keys[account.id].find(
          (candidate) => candidate.id === keyId,
        );
        if (init?.method !== "DELETE" || !held) return { status: 404 };
        keys[account.id].splice(keys[account.id].indexOf(held), 1);
        account.keyCount = keys[account.id].length;
        return { status: 204 };
      },
    ]),
  ];
  const workspaceRoutes = (workspace: string) => ({
    [serviceAccountsOf(workspace)]: (init?: RequestInit): Reply => {
      if (init?.method !== "POST")
        return {
          status: 200,
          body: accounts.filter(
            (account) => account.workspaceName === workspace,
          ),
        };
      const asked = JSON.parse(String(init.body));
      const secret = secrets.shift() as string;
      const first = key(secret.slice(0, 12), "2026-12-07T09:30:00Z");
      const added: Account = {
        id: `sa-${asked.name}`,
        name: asked.name,
        workspaceName: workspace,
        roleId: asked.role.toLowerCase(),
        roleName: asked.role,
        purpose: asked.purpose,
        keyCount: isAdmin ? 1 : 0,
        lastUsedAt: null,
        status: isAdmin ? "ACTIVE" : "PENDING_APPROVAL",
        requestedByAccount: principal.account,
        requestedByName: principal.name,
      };
      accounts.push(added);
      keys[added.id] = isAdmin ? [first] : [];
      return {
        status: 201,
        body: isAdmin ? { ...added, initialKey: { ...first, secret } } : added,
      };
    },
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${workspace}/members`]: {
      status: 200,
      body: RD_MEMBERS,
    },
  });
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    ...workspaceRoutes(RD),
    ...workspaceRoutes(CS),
    [ALL_SERVICE_ACCOUNTS]: () =>
      isAdmin ? { status: 200, body: accounts } : { status: 403 },
    ...Object.fromEntries(accounts.flatMap(keyRoutes)),
  });
  return { fetchSpy, state };
};

const seeded = () => {
  const accounts: Account[] = [
    ...RD_SERVICE_ACCOUNTS.map((account) => ({ ...account })),
    {
      id: "sa-online-assistant-feedback",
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
  const keys: Record<string, Key[]> = {
    "sa-support-agent-prod": [key("opik_sa_7f3a", "2026-11-20T09:00:00Z")],
    "sa-ci-regression-eval": [
      key("opik_sa_c91e", "2026-11-16T09:00:00Z"),
      key("opik_sa_02bd", "2026-11-17T09:00:00Z"),
    ],
    "sa-rag-search-prompts": [],
    "sa-online-assistant-feedback": [
      key("opik_sa_55a0", "2026-11-19T09:00:00Z"),
    ],
  };
  return { accounts, keys };
};

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td" })).closest(
    "tr",
  ) as HTMLElement;

const openAccess = async (workspace: string, tab: RegExp = /服务账号/) => {
  await openInBrowser(`/${workspace}/access`);
  fireEvent.click(await screen.findByRole("tab", { name: tab }));
};

/** Opens 「管理 Key」 of the service account and returns the dialog. */
const openKeys = async (name: string, button = "管理 Key") => {
  fireEvent.click(
    within(await rowOf(name)).getByRole("button", { name: button }),
  );
  return screen.findByRole("dialog");
};

const keyRows = (dialog: HTMLElement) =>
  within(dialog).queryAllByRole("row").slice(1);

let restoreOpik: () => void;
let writeText: ReturnType<typeof vi.fn>;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
  writeText = vi.fn(async () => undefined);
  Object.defineProperty(navigator, "clipboard", {
    value: { writeText },
    configurable: true,
  });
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

describe("US-SA-03 AC-1: a new key is shown in full once", () => {
  it("李娜 adds a key to support-agent-prod and sees it in full, the notice and the configuration for rd-agent-platform", async () => {
    const { fetchSpy } = managementService(LI_NA);
    await openAccess(RD);
    const dialog = await openKeys("support-agent-prod");

    expect(
      within(dialog).getByRole("heading", {
        name: "API Key · support-agent-prod",
      }),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));

    expect(await within(dialog).findByText(SECRETS[0])).toBeInTheDocument();
    expect(
      within(dialog).getByText("请立即复制这把 Key。关闭后将无法再次查看。"),
    ).toBeInTheDocument();
    const example = within(dialog).getByText(/export OPIK_WORKSPACE=/);
    expect(example.textContent).toBe(
      [
        `export OPIK_URL_OVERRIDE=${window.location.origin}/api`,
        "export OPIK_API_KEY=<这把 Key>",
        `export OPIK_WORKSPACE=${RD}`,
      ].join("\n"),
    );
    expect(
      fetchSpy.mock.calls.some(
        ([input, init]) =>
          String(input).endsWith(
            `/workspaces/${RD}/service-accounts/sa-support-agent-prod/keys`,
          ) && init?.method === "POST",
      ),
    ).toBe(true);
  });
});

describe("US-SA-03 AC-5: copying the key", () => {
  it("李娜 clicks 复制 next to the full key: it is on the clipboard and 已复制到剪贴板 is shown", async () => {
    managementService(LI_NA);
    await openAccess(RD);
    const dialog = await openKeys("support-agent-prod");
    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));
    await within(dialog).findByText(SECRETS[0]);

    fireEvent.click(within(dialog).getByRole("button", { name: "复制" }));

    expect(await screen.findByText("已复制到剪贴板")).toBeInTheDocument();
    expect(writeText).toHaveBeenCalledWith(SECRETS[0]);
  });
});

describe("US-SA-03 AC-2: after closing, only the prefix is shown", () => {
  it("李娜 reopens support-agent-prod's keys: each by prefix and dots with its creation time, the full key gone", async () => {
    managementService(LI_NA);
    await openAccess(RD);
    let dialog = await openKeys("support-agent-prod");
    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));
    await within(dialog).findByText(SECRETS[0]);
    fireEvent.click(within(dialog).getByRole("button", { name: "完成" }));
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );

    dialog = await openKeys("support-agent-prod");

    await waitFor(() => expect(keyRows(dialog)).toHaveLength(2));
    expect(within(dialog).queryByText(SECRETS[0])).not.toBeInTheDocument();
    expect(
      within(dialog).queryByText("请立即复制这把 Key。关闭后将无法再次查看。"),
    ).not.toBeInTheDocument();
    expect(
      within(dialog).queryByRole("button", { name: "复制" }),
    ).not.toBeInTheDocument();
    expect(
      within(dialog)
        .getAllByRole("columnheader")
        .map((cell) => cell.textContent),
    ).toEqual(["Key", "创建时间", ""]);
    const [old, added] = keyRows(dialog);
    expect(within(old).getByText("opik_sa_7f3a••••••••")).toBeInTheDocument();
    expect(within(old).getByText(/^2026-11-20 \d\d:\d\d$/)).toBeInTheDocument();
    expect(
      within(added).getByText(`${SECRETS[0].slice(0, 12)}••••••••`),
    ).toBeInTheDocument();
    expect(
      within(added).getByText(/^2026-12-07 \d\d:\d\d$/),
    ).toBeInTheDocument();
    expect(dialog.textContent).not.toContain(SECRETS[0]);
  });
});

describe("US-SA-03 AC-3: a service account can have several keys", () => {
  it("ci-regression-eval with 2 keys gets a third: 3 rows, and the service account list shows 3", async () => {
    managementService(LI_NA);
    await openAccess(RD);
    expect(
      within(await rowOf("ci-regression-eval")).getAllByRole("cell")[3],
    ).toHaveTextContent("2");
    const dialog = await openKeys("ci-regression-eval");
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(2));

    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));

    await waitFor(() => expect(keyRows(dialog)).toHaveLength(3));
    fireEvent.click(within(dialog).getByRole("button", { name: "完成" }));
    await waitFor(async () =>
      expect(
        within(await rowOf("ci-regression-eval")).getAllByRole("cell")[3],
      ).toHaveTextContent("3"),
    );
  });
});

describe("US-SA-03 AC-4: deleting a key", () => {
  it("李娜 deletes opik_sa_c91e of ci-regression-eval: 「Key 已删除」 and one row left", async () => {
    const { fetchSpy } = managementService(LI_NA);
    await openAccess(RD);
    const dialog = await openKeys("ci-regression-eval");
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(2));
    const c91e = within(dialog)
      .getByText("opik_sa_c91e••••••••")
      .closest("tr") as HTMLElement;

    fireEvent.click(within(c91e).getByRole("button", { name: "删除" }));

    expect(await screen.findByText("Key 已删除")).toBeInTheDocument();
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(1));
    expect(
      within(dialog).getByText("opik_sa_02bd••••••••"),
    ).toBeInTheDocument();
    expect(
      fetchSpy.mock.calls.some(
        ([input, init]) =>
          String(input).endsWith(
            `/service-accounts/sa-ci-regression-eval/keys/key-opik_sa_c91e`,
          ) && init?.method === "DELETE",
      ),
    ).toBe(true);
    fireEvent.click(within(dialog).getByRole("button", { name: "完成" }));
    await waitFor(async () =>
      expect(
        within(await rowOf("ci-regression-eval")).getAllByRole("cell")[3],
      ).toHaveTextContent("1"),
    );
  });

  it("deleting a key clears a full key just shown, and the last one leaves 没有 Key", async () => {
    managementService(LI_NA);
    await openAccess(RD);
    const dialog = await openKeys("support-agent-prod");
    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));
    await within(dialog).findByText(SECRETS[0]);
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(2));

    for (const prefix of ["opik_sa_7f3a", SECRETS[0].slice(0, 12)]) {
      const row = (
        await within(dialog).findByText(`${prefix}••••••••`)
      ).closest("tr") as HTMLElement;
      fireEvent.click(within(row).getByRole("button", { name: "删除" }));
      await waitFor(() =>
        expect(
          within(dialog).queryByText(`${prefix}••••••••`),
        ).not.toBeInTheDocument(),
      );
    }

    expect(within(dialog).queryByText(SECRETS[0])).not.toBeInTheDocument();
    expect(await within(dialog).findByText("没有 Key")).toBeInTheDocument();
  });
});

describe("US-SA-03 AC-6: the platform admin manages keys too", () => {
  it("张伟 adds a key to online-assistant-feedback from the admin console; 周婷 then sees 2 keys in cs-chatbot", async () => {
    const { state, fetchSpy } = managementService(ZHANG_WEI);
    await openInBrowser("/admin/service-accounts");
    const dialog = await openKeys("online-assistant-feedback");
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(1));

    fireEvent.click(within(dialog).getByRole("button", { name: "新增 Key" }));

    expect(await within(dialog).findByText(SECRETS[0])).toBeInTheDocument();
    expect(
      within(dialog).getByText(/export OPIK_WORKSPACE=/).textContent,
    ).toContain(`export OPIK_WORKSPACE=${CS}`);
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(2));
    expect(
      fetchSpy.mock.calls.some(
        ([input, init]) =>
          String(input).endsWith(
            `/workspaces/${CS}/service-accounts/sa-online-assistant-feedback/keys`,
          ) && init?.method === "POST",
      ),
    ).toBe(true);
    fireEvent.click(within(dialog).getByRole("button", { name: "完成" }));
    await waitFor(async () =>
      expect(
        within(await rowOf("online-assistant-feedback")).getAllByRole(
          "cell",
        )[4],
      ).toHaveTextContent("2"),
    );

    cleanup();
    managementService(ZHOU_TING, state);
    await openAccess(CS);
    expect(
      within(await rowOf("online-assistant-feedback")).getAllByRole("cell")[3],
    ).toHaveTextContent("2");
  });
});

describe("US-SA-03 AC-7: the platform admin's own service account is in effect at once", () => {
  it("张伟 creates search-eval-ci in rd-agent-platform with no approval and gets its first key in full", async () => {
    const { fetchSpy } = managementService(ZHANG_WEI);
    await openAccess(RD);
    await rowOf("support-agent-prod");

    expect(
      screen.queryByText(
        "新建服务账号需要平台管理员审批，通过后才能生成 Key。",
      ),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "申请服务账号" }),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "创建服务账号" }));
    const form = await screen.findByRole("dialog");
    expect(
      within(form).getByRole("heading", { name: "创建服务账号" }),
    ).toBeInTheDocument();
    expect(
      within(form).queryByText(
        "提交后由平台管理员审批。通过后你可以在这里生成 Key。",
      ),
    ).not.toBeInTheDocument();
    fireEvent.change(within(form).getByLabelText("名称"), {
      target: { value: "search-eval-ci" },
    });
    fireEvent.change(within(form).getByLabelText("角色"), {
      target: { value: "Write" },
    });
    fireEvent.change(within(form).getByLabelText("用途说明"), {
      target: { value: "搜索组流水线写入评测结果" },
    });
    fireEvent.click(within(form).getByRole("button", { name: "创建" }));

    const keys = await screen.findByRole("heading", {
      name: "API Key · search-eval-ci",
    });
    const dialog = keys.closest("[role=dialog]") as HTMLElement;
    expect(within(dialog).getByText(SECRETS[0])).toBeInTheDocument();
    expect(
      within(dialog).getByText("请立即复制这把 Key。关闭后将无法再次查看。"),
    ).toBeInTheDocument();
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(1));
    const created = requestBodies(
      fetchSpy,
      `/enterprise-api/workspaces/${RD}/service-accounts`,
    );
    expect(created).toEqual([
      {
        name: "search-eval-ci",
        role: "Write",
        purpose: "搜索组流水线写入评测结果",
      },
    ]);

    fireEvent.click(within(dialog).getByRole("button", { name: "完成" }));
    const row = await rowOf("search-eval-ci");
    expect(within(row).getByText("已生效")).toBeInTheDocument();
    expect(within(row).getAllByRole("cell")[3]).toHaveTextContent("1");
  });

  it("李娜, a manager, still requests one that waits for approval", async () => {
    managementService(LI_NA);
    await openAccess(RD);

    expect(
      await screen.findByText(
        "新建服务账号需要平台管理员审批，通过后才能生成 Key。",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "申请服务账号" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "创建服务账号" }),
    ).not.toBeInTheDocument();
  });
});

const requestBodies = (
  spy: ReturnType<typeof fakeEnterpriseApi>,
  path: string,
) =>
  spy.mock.calls
    .filter(
      ([input, init]) =>
        new URL(String(input), "http://localhost").pathname === path &&
        init?.method === "POST",
    )
    .map(([, init]) => JSON.parse(String(init?.body)));

describe("US-SA-03: keys in English (rule 8)", () => {
  it("shows the dialog, notice, buttons, columns, empty state and toasts in English", async () => {
    switchTo("en");
    managementService(LI_NA);
    await openAccess(RD, /Service accounts/);
    const dialog = await openKeys("support-agent-prod", "Keys");

    expect(
      within(dialog).getByRole("heading", {
        name: "API Key · support-agent-prod",
      }),
    ).toBeInTheDocument();
    await waitFor(() => expect(keyRows(dialog)).toHaveLength(1));
    expect(
      within(dialog)
        .getAllByRole("columnheader")
        .map((cell) => cell.textContent),
    ).toEqual(["Key", "Created", ""]);
    fireEvent.click(within(dialog).getByRole("button", { name: "Add key" }));
    expect(
      await within(dialog).findByText(
        "Copy this key now. It will not be shown again.",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(/export OPIK_API_KEY=/).textContent,
    ).toContain("export OPIK_API_KEY=<this key>");
    fireEvent.click(within(dialog).getByRole("button", { name: "Copy" }));
    expect(await screen.findByText("Copied to clipboard")).toBeInTheDocument();

    for (const prefix of ["opik_sa_7f3a", SECRETS[0].slice(0, 12)]) {
      const row = (
        await within(dialog).findByText(`${prefix}••••••••`)
      ).closest("tr") as HTMLElement;
      fireEvent.click(within(row).getByRole("button", { name: "Delete" }));
      await waitFor(() =>
        expect(
          within(dialog).queryByText(`${prefix}••••••••`),
        ).not.toBeInTheDocument(),
      );
    }
    expect(await screen.findAllByText("Key deleted")).not.toHaveLength(0);
    expect(within(dialog).getByText("No keys")).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "Done" }),
    ).toBeInTheDocument();
  });

  it("the platform admin is offered Create service account, with Read and Write", async () => {
    switchTo("en");
    managementService(ZHANG_WEI);
    await openAccess(RD, /Service accounts/);

    fireEvent.click(
      await screen.findByRole("button", { name: "Create service account" }),
    );
    const form = await screen.findByRole("dialog");
    expect(
      within(form).getByRole("heading", { name: "Create service account" }),
    ).toBeInTheDocument();
    expect(
      within(within(form).getByLabelText("Role"))
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Write", "Read"]);
    expect(
      within(form).getByRole("button", { name: "Create" }),
    ).toBeInTheDocument();
  });
});
