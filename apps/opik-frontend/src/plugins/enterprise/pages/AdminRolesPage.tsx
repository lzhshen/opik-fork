import React from "react";
import { useQuery } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { RoleSummary, fetchRoles } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";

export const ROLES_QUERY_KEY = ["enterprise", "admin-roles"];

const NONE = "—";

/**
 * A role as the roles list names it (prototype `aRoles()`): in Chinese a built-in role's name is followed by its
 * English one (「读写 Write」); in English, and for custom roles, just the name.
 */
const useRowLabel = () => {
  const { locale } = useLocale();
  return (role: RoleSummary) =>
    role.kind === "BUILT_IN" && locale === "zh"
      ? `${formatRoleLabel(role.name, locale)} ${role.name}`
      : formatRoleLabel(role.name, locale);
};

/**
 * The admin console's roles (prototype `aRoles()`, US-ROLE-01): every role with how many use it. The built-in
 * roles can only be duplicated; the service refuses changing or deleting them as well.
 */
const AdminRolesPage: React.FC = () => {
  const { adminConsole, adminRoles: messages } = useMessages();
  const rowLabel = useRowLabel();
  const { data } = useQuery({ queryKey: ROLES_QUERY_KEY, queryFn: fetchRoles });
  const descriptions: Record<string, string> = messages;
  const baseLabelOf = (role: RoleSummary) => {
    const base = data?.roles.find(({ id }) => id === role.baseRole);
    return base ? formatRoleLabel(base.name) : NONE;
  };

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.roles}</h1>
      <p className="comet-body-s rounded border bg-muted px-4 py-3 text-muted-slate">
        {messages.intro}
      </p>
      {data === null ? (
        <p role="alert" className="comet-body-s text-destructive">
          {messages.listUnavailable}
        </p>
      ) : (
        <Table aria-label={messages.rolesTable}>
          <TableHeader>
            <TableRow>
              <TableHead>{messages.role}</TableHead>
              <TableHead>{messages.type}</TableHead>
              <TableHead>{messages.description}</TableHead>
              <TableHead>{messages.basedOn}</TableHead>
              <TableHead>{messages.members}</TableHead>
              <TableHead>{messages.workspaces}</TableHead>
              <TableHead className="text-right">{messages.actions}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {data?.roles.map((role) => (
              <TableRow key={role.id}>
                <TableCell className="whitespace-nowrap font-medium">
                  {rowLabel(role)}
                </TableCell>
                <TableCell>
                  {role.kind === "BUILT_IN" ? messages.builtIn : messages.custom}
                </TableCell>
                <TableCell className="text-muted-slate">
                  {role.kind === "BUILT_IN" ? descriptions[role.name] : ""}
                </TableCell>
                <TableCell>
                  {baseLabelOf(role)}
                </TableCell>
                <TableCell>{role.memberCount}</TableCell>
                <TableCell>{role.workspaceCount}</TableCell>
                <TableCell className="whitespace-nowrap text-right">
                  <Button type="button" variant="ghost" size="sm" disabled>
                    {messages.duplicate}
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </AdminConsolePage>
  );
};

export default AdminRolesPage;
