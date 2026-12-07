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
  BuiltInRole,
  GAO_PENG,
  LI_NA,
  RD_MEMBERS,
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
const CS = "cs-chatbot";
const SEARCH = "rd-search-team";

type Manager = { account: string; name: string };
type Row = {
  name: string;
  status: string;
  managers: Manager[];
  memberCount: number;
  serviceAccountCount: number;
  createdAt: string;
};
type Member = (typeof RD_MEMBERS)[number];

const employeeOf = ({ account, name, department }: typeof GAO_PENG) => ({
  account,
  name,
  department,
});

/** The employee directory (CAP-DIR) as `searchAdmissibleEmployees` asks it: platform admins already left out. */
const DIRECTORY = [GAO_PENG, WANG_LEI, LI_NA].map(employeeOf);

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, () => 200, {});
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/**
 * 张伟 signed in to a management service holding rd-agent-platform (fixtures.md) and rd-search-team, created for
 * the acceptance without a manager. It appoints managers the way the real one answers: 200 with the updated row.
 */
const zhangWeiAppointing = (
  directory: (keyword: string) => { status: number; body?: unknown } = (
    keyword,
  ) => ({
    status: 200,
    body: DIRECTORY.filter(
      ({ account, name }) => name.includes(keyword) || account.includes(keyword),
    ),
  }),
) => {
  const rows: Row[] = [
    {
      name: RD,
      status: "ACTIVE",
      managers: [{ account: "li.na", name: "李娜" }],
      memberCount: 3,
      serviceAccountCount: 0,
      createdAt: "2026-11-03T09:00:00Z",
    },
    {
      name: SEARCH,
      status: "ACTIVE",
      managers: [],
      memberCount: 0,
      serviceAccountCount: 0,
      createdAt: "2026-12-07T08:00:00Z",
    },
  ];
  const members: Record<string, Member[]> = {
    [RD]: [...RD_MEMBERS],
    [SEARCH]: [],
  };
  const appointed: { workspace: string; body: unknown }[] = [];
  const managersRoute = (workspace: string) => (init?: RequestInit) => {
    const body = JSON.parse(String(init?.body));
    appointed.push({ workspace, body });
    const person = DIRECTORY.find(({ account }) => account === body.account)!;
    const row = rows.find(({ name }) => name === workspace)!;
    const existing = members[workspace].find(
      ({ account }) => account === person.account,
    );
    if (existing) {
      existing.roleId = "manage";
      existing.roleName = "Manage";
    } else {
      members[workspace].push({
        ...person,
        roleId: "manage",
        roleName: "Manage",
        joinedAt: "2026-12-07T08:00:00Z",
        neverSignedIn: true,
      });
    }
    row.managers = [
      ...row.managers,
      { account: person.account, name: person.name },
    ];
    row.memberCount = members[workspace].length;
    return { status: 200, body: row };
  };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": () => ({ status: 200, body: rows }),
    "/enterprise-api/directory/employees": (_init, url) =>
      directory(url.searchParams.get("q") ?? ""),
    [`/enterprise-api/workspaces/${RD}/members`]: () => ({
      status: 200,
      body: members[RD],
    }),
    [`/enterprise-api/workspaces/${SEARCH}/members`]: () => ({
      status: 200,
      body: members[SEARCH],
    }),
    [`/enterprise-api/workspaces/${RD}/managers`]: managersRoute(RD),
    [`/enterprise-api/workspaces/${SEARCH}/managers`]: managersRoute(SEARCH),
  });
  return { fetchSpy, appointed };
};

/** The table row of this workspace, once the list has loaded. */
const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td *, td" })).closest(
    "tr",
  ) as HTMLElement;

const managersCell = (row: HTMLElement) => within(row).getAllByRole("cell")[1];

const openAppointDialog = async (workspace: string, button = "指定管理者") => {
  fireEvent.click(
    within(await rowOf(workspace)).getByRole("button", { name: button }),
  );
  return screen.findByRole("dialog");
};

const search = (dialog: HTMLElement, keyword: string, placeholder = "按姓名、账号或部门搜索员工") =>
  fireEvent.change(within(dialog).getByPlaceholderText(placeholder), {
    target: { value: keyword },
  });

const pick = async (dialog: HTMLElement, name: string) =>
  fireEvent.click(
    await within(dialog).findByRole("button", { name: new RegExp(name) }),
  );

describe("US-WS-02 AC-1: appointing someone who is not a member yet", () => {
  it("张伟 appoints 高鹏 as manager of rd-search-team, which had none", async () => {
    const { appointed } = zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(SEARCH);
    expect(
      within(dialog).getByRole("heading", { name: `指定管理者 · ${SEARCH}` }),
    ).toBeInTheDocument();
    search(dialog, "高鹏");
    await pick(dialog, "高鹏");
    expect(
      within(dialog).getByText("将加入本工作区并成为管理者。"),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "确定" }));

    expect(
      await screen.findByText(`高鹏 已成为 ${SEARCH} 的管理者`),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(appointed).toEqual([
      { workspace: SEARCH, body: { account: "gao.peng" } },
    ]);
    await waitFor(async () =>
      expect(managersCell(await rowOf(SEARCH))).toHaveTextContent(/^高鹏$/),
    );
  });
});
