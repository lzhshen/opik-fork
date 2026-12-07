import React, { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";

import { Input } from "@/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { EnterpriseUser, fetchUsers, fetchWorkspaceCounts } from "../api";
import { useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import AdminConsolePage from "./AdminConsolePage";
import PlatformRoleSelect from "./PlatformRoleSelect";

export const USERS_QUERY_KEY = ["enterprise", "admin-users"];

const NOT_AVAILABLE = "—";

/** `YYYY-MM-DD HH:mm:ss` in the browser's time zone. */
const formatDateTime = (iso: string) => {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ` +
    `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
  );
};

const UserRow: React.FC<{
  user: EnterpriseUser;
  isSelf: boolean;
  lastPlatformAdmin: boolean;
  workspaceCount: number | undefined;
}> = ({ user, isSelf, lastPlatformAdmin, workspaceCount }) => {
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
    </TableRow>
  );
};

/**
 * The admin console's users (prototype `aUsers()`, US-USR-01): everyone who ever signed in, searchable by name,
 * account or department; another platform admin grants or takes back platform admin in the row (US-USR-02). The people come from identity and how many workspaces each is in from the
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
  // Who else is an active platform admin is judged on everyone, not on the rows a search left (rule 1).
  const { data: everyone } = useQuery({
    queryKey: [...USERS_QUERY_KEY, ""],
    queryFn: () => fetchUsers(""),
  });
  const activePlatformAdmins = everyone
    ? everyone
        .filter(
          (user) =>
            user.platformRole === "PLATFORM_ADMIN" && user.status === "ACTIVE",
        )
        .map((user) => user.account)
    : undefined;
  const isLastPlatformAdmin = (user: EnterpriseUser) =>
    user.platformRole === "PLATFORM_ADMIN" &&
    (activePlatformAdmins ?? []).filter((account) => account !== user.account)
      .length < 1;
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
            </TableRow>
          </TableHeader>
          <TableBody>
            {users.map((user) => (
              <UserRow
                key={user.account}
                user={user}
                isSelf={user.account === principal?.account}
                lastPlatformAdmin={isLastPlatformAdmin(user)}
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
