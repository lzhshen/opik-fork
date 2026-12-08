import React, { useState } from "react";
import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";

import { Button } from "@/ui/button";
import { Input } from "@/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { useToast } from "@/ui/use-toast";
import {
  EnterpriseUser,
  changeUserStatus,
  fetchUsers,
  fetchWorkspaceCounts,
} from "../api";
import { useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import AdminConsolePage from "./AdminConsolePage";
import PlatformRoleSelect from "./PlatformRoleSelect";

export const USERS_QUERY_KEY = ["enterprise", "admin-users"];

const NOT_AVAILABLE = "—";

/** `YYYY-MM-DD HH:mm:ss` in the browser's time zone. */
export const formatDateTime = (iso: string) => {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ` +
    `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
  );
};

/**
 * 停用 / 恢复 (prototype `toggleActive`, rule 5): never on one's own row, nor on the last active employee platform
 * admin's; the service refuses both as well.
 */
const StatusAction: React.FC<{ user: EnterpriseUser; locked: boolean }> = ({
  user,
  locked,
}) => {
  const { adminUsers: messages } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const active = user.status === "ACTIVE";
  const changing = useMutation({
    mutationFn: () =>
      changeUserStatus(user.account, active ? "deactivate" : "reactivate"),
    onSuccess: async (updated) => {
      if (updated === null) {
        toast({ variant: "destructive", description: messages.changeFailed });
        return;
      }
      toast({
        description:
          updated.status === "ACTIVE"
            ? messages.reactivatedToast
            : messages.deactivatedToast,
      });
      await queryClient.invalidateQueries({ queryKey: USERS_QUERY_KEY });
    },
    onError: () =>
      toast({ variant: "destructive", description: messages.changeFailed }),
  });

  return (
    <Button
      variant="ghost"
      size="sm"
      disabled={locked || changing.isPending}
      onClick={() => changing.mutate()}
    >
      {active ? messages.deactivate : messages.reactivate}
    </Button>
  );
};

const UserRow: React.FC<{
  user: EnterpriseUser;
  isSelf: boolean;
  lastPlatformAdmin: boolean;
  lastActiveAdmin: boolean;
  workspaceCount: number | undefined;
}> = ({ user, isSelf, lastPlatformAdmin, lastActiveAdmin, workspaceCount }) => {
  const { adminUsers: messages } = useMessages();
  const platformAdmin = user.platformRole === "PLATFORM_ADMIN";
  return (
    <TableRow>
      <TableCell>
        <div className="font-medium">
          {user.name}
          {isSelf && (
            <span className="comet-body-xs ml-2 rounded bg-muted px-1.5 py-0.5 text-muted-slate">
              {messages.you}
            </span>
          )}
        </div>
        <div className="comet-body-xs text-muted-slate">{user.account}</div>
      </TableCell>
      <TableCell className="text-muted-slate">
        {user.department || NOT_AVAILABLE}
      </TableCell>
      <TableCell>
        <PlatformRoleSelect
          user={user}
          locked={isSelf || lastPlatformAdmin}
          usersQueryKey={USERS_QUERY_KEY}
        />
      </TableCell>
      <TableCell>
        {platformAdmin
          ? messages.allWorkspaces
          : (workspaceCount ?? NOT_AVAILABLE)}
      </TableCell>
      <TableCell className="text-muted-slate">
        {user.lastSignInAt ? formatDateTime(user.lastSignInAt) : NOT_AVAILABLE}
      </TableCell>
      <TableCell>
        {user.status === "ACTIVE" ? (
          <span className="comet-body-xs rounded bg-green-100 px-1.5 py-0.5 text-green-800">
            {messages.active}
          </span>
        ) : (
          <span className="comet-body-xs rounded bg-destructive/10 px-1.5 py-0.5 text-destructive">
            {messages.deactivated}
          </span>
        )}
      </TableCell>
      <TableCell className="text-right">
        <StatusAction user={user} locked={isSelf || lastActiveAdmin} />
      </TableCell>
    </TableRow>
  );
};

const isActiveAdmin = (user: EnterpriseUser) =>
  user.platformRole === "PLATFORM_ADMIN" && user.status === "ACTIVE";

/**
 * The admin console's users (prototype `aUsers()`, US-USR-01): everyone who ever signed in, searchable by name,
 * account or department; another platform admin grants or takes back platform admin in the row (US-USR-02) and
 * deactivates or reactivates people (US-USR-03). The people come from identity and how many workspaces each is in from the
 * workspace module (design §2.2: the page puts the two together). A platform admin is in all workspaces. Platform
 * admins only: anyone else opening it is sent back by the WorkspacePreloader before it is rendered.
 */
const AdminUsersPage: React.FC = () => {
  const { adminConsole, adminUsers: messages } = useMessages();
  const principal = usePrincipal();
  const [keyword, setKeyword] = useState("");
  const trimmed = keyword.trim();
  const { data: users, isPending } = useQuery({
    queryKey: [...USERS_QUERY_KEY, trimmed],
    queryFn: () => fetchUsers(trimmed),
    placeholderData: keepPreviousData,
  });
  // Who else is an active employee platform admin is judged on everyone, not on the rows a search left (rules 1 & 5).
  // The unfiltered list shares its cache entry with the page when nothing is searched; the built-in admin is never listed.
  const { data: everyone } = useQuery({
    queryKey: [...USERS_QUERY_KEY, ""],
    queryFn: () => fetchUsers(""),
  });
  const activePlatformAdmins = everyone
    ? everyone.filter(isActiveAdmin).map((user) => user.account)
    : undefined;
  const isLastPlatformAdmin = (user: EnterpriseUser) =>
    user.platformRole === "PLATFORM_ADMIN" &&
    (activePlatformAdmins ?? []).filter((account) => account !== user.account)
      .length < 1;
  const activeAdmins = activePlatformAdmins?.length ?? 0;
  const accounts = (users ?? [])
    .filter((user) => user.platformRole !== "PLATFORM_ADMIN")
    .map((user) => user.account);
  const { data: counts } = useQuery({
    queryKey: [...USERS_QUERY_KEY, "workspace-counts", accounts],
    queryFn: () => fetchWorkspaceCounts(accounts),
    enabled: accounts.length > 0,
  });

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.users}</h1>
      <p className="comet-body-s rounded border bg-muted px-4 py-3 text-muted-slate">
        {messages.intro}
      </p>
      <Input
        className="w-72"
        value={keyword}
        placeholder={messages.search}
        onChange={(event) => setKeyword(event.target.value)}
      />
      {users === null && (
        <p role="alert" className="comet-body-s text-destructive">
          {messages.listUnavailable}
        </p>
      )}
      {!isPending && users && users.length === 0 && (
        <p className="comet-body-s px-2 py-6 text-center text-muted-slate">
          {messages.noUsers}
        </p>
      )}
      {!isPending && users && users.length > 0 && (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{messages.nameAndAccount}</TableHead>
              <TableHead>{messages.department}</TableHead>
              <TableHead>{messages.platformRole}</TableHead>
              <TableHead>{messages.workspaces}</TableHead>
              <TableHead>{messages.lastSignIn}</TableHead>
              <TableHead>{messages.status}</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {users.map((user) => (
              <UserRow
                key={user.account}
                user={user}
                isSelf={user.account === principal?.account}
                lastPlatformAdmin={isLastPlatformAdmin(user)}
                lastActiveAdmin={isActiveAdmin(user) && activeAdmins < 2}
                workspaceCount={
                  counts ? (counts[user.account] ?? 0) : undefined
                }
              />
            ))}
          </TableBody>
        </Table>
      )}
    </AdminConsolePage>
  );
};

export default AdminUsersPage;
