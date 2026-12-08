import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import { useToast } from "@/ui/use-toast";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { NewCustomRole, RoleCatalog, RoleSummary, fetchRoles } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";
import CustomRoleDialog from "./CustomRoleDialog";
import DeleteCustomRoleDialog from "./DeleteCustomRoleDialog";

export const ROLES_QUERY_KEY = ["enterprise", "admin-roles"];

const NONE = "—";

const BLANK: NewCustomRole = {
  name: "",
  description: "",
  baseRole: "read",
  added: [],
  removed: [],
};

/** The permissions of a custom role's base role; null for a built-in role. */
const basePermissionsOf = (catalog: RoleCatalog, role: RoleSummary) =>
  role.kind === "CUSTOM"
    ? new Set(
        catalog.roles.find(({ id }) => id === role.baseRole)?.permissions ?? [],
      )
    : null;

/**
 * A custom role's base role, description and the permission names that differ from the base role, as the dialog
 * opens with them; named `name`.
 */
const adjustmentsOf = (
  catalog: RoleCatalog,
  role: RoleSummary,
  name = role.name,
): NewCustomRole => {
  const base = basePermissionsOf(catalog, role) ?? new Set<string>();
  const names = catalog.permissions.map((permission) => permission.name);
  return {
    name,
    description: role.description ?? "",
    baseRole: role.baseRole ?? BLANK.baseRole,
    added: names.filter(
      (permission) =>
        role.permissions.includes(permission) && !base.has(permission),
    ),
    removed: names.filter(
      (permission) =>
        !role.permissions.includes(permission) && base.has(permission),
    ),
  };
};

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
 * 权限对照表 (prototype `aRoles()`): the 41 names in use group by group, each with its display name and permission
 * name (`*` on the five the management service adds), and a tick for every role that grants it.
 */
const PermissionMatrix: React.FC<{ catalog: RoleCatalog }> = ({ catalog }) => {
  const { adminRoles: messages, permissions: names } = useMessages();
  const groups: Record<string, string> = messages;
  const displayNames: Record<string, string> = names;
  const { customRoles: customText } = useMessages();
  const grants = catalog.roles.map((role) => new Set(role.permissions));
  const bases = catalog.roles.map((role) => basePermissionsOf(catalog, role));

  return (
    <>
      <h2 className="comet-title-s">{messages.matrix}</h2>
      <Table aria-label={messages.matrix}>
        <TableHeader>
          <TableRow>
            <TableHead>{messages.permission}</TableHead>
            {catalog.roles.map((role) => (
              <TableHead key={role.id} className="text-center">
                {formatRoleLabel(role.name)}
              </TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          <TableRow>
            <TableCell className="text-muted-slate">{messages.count}</TableCell>
            {catalog.roles.map((role) => (
              <TableCell key={role.id} className="text-center text-muted-slate">
                {
                  catalog.permissions.filter(({ name }) =>
                    role.permissions.includes(name),
                  ).length
                }
              </TableCell>
            ))}
          </TableRow>
          {catalog.permissions.map((permission, index) => (
            <React.Fragment key={permission.name}>
              {permission.group !== catalog.permissions[index - 1]?.group && (
                <TableRow className="bg-muted">
                  <TableHead
                    scope="row"
                    colSpan={catalog.roles.length + 1}
                    className="comet-body-xs-accented h-8 text-muted-slate"
                  >
                    {groups[permission.group]}
                  </TableHead>
                </TableRow>
              )}
              <TableRow>
                <TableCell>
                  {displayNames[permission.name]}{" "}
                  <span className="comet-body-xs font-mono text-muted-slate">
                    {permission.own ? `${permission.name} *` : permission.name}
                  </span>
                </TableCell>
                {grants.map((granted, column) => {
                  const base = bases[column];
                  const differs =
                    base !== null &&
                    granted.has(permission.name) !== base.has(permission.name);
                  return (
                    <TableCell
                      key={catalog.roles[column].id}
                      className={
                        differs ? "bg-primary-100 text-center" : "text-center"
                      }
                    >
                      {granted.has(permission.name) ? "✓" : NONE}
                    </TableCell>
                  );
                })}
              </TableRow>
            </React.Fragment>
          ))}
        </TableBody>
      </Table>
      <p className="comet-body-xs text-muted-slate">
        {customText.shadedLegend}
      </p>
      <p className="comet-body-xs text-muted-slate">{messages.note}</p>
    </>
  );
};

/**
 * The admin console's roles (prototype `aRoles()`, US-ROLE-01): every role with how many use it. The built-in
 * roles can only be duplicated; the service refuses changing or deleting them as well. 创建自定义角色 and 复制 open
 * the custom role dialog (US-ROLE-02); a copy is named 「原名 副本」 and a copy of Manage starts from Write. A custom
 * role can also be edited in the same dialog, or deleted once nobody holds it (US-ROLE-03).
 */
const AdminRolesPage: React.FC = () => {
  const {
    adminConsole,
    adminRoles: messages,
    customRoles: customText,
  } = useMessages();
  const rowLabel = useRowLabel();
  const [draft, setDraft] = useState<NewCustomRole | null>(null);
  const [editing, setEditing] = useState<RoleSummary | null>(null);
  const [deleting, setDeleting] = useState<RoleSummary | null>(null);
  const { toast } = useToast();
  const [opened, setOpened] = useState(0);
  const { data } = useQuery({ queryKey: ROLES_QUERY_KEY, queryFn: fetchRoles });
  const descriptions: Record<string, string> = messages;
  const baseLabelOf = (role: RoleSummary) => {
    const base = data?.roles.find(({ id }) => id === role.baseRole);
    return base ? formatRoleLabel(base.name) : NONE;
  };
  const open = (next: NewCustomRole, role: RoleSummary | null = null) => {
    setDraft(next);
    setEditing(role);
    setOpened((count) => count + 1);
  };
  /** `askDelRole`: a role members still hold cannot be deleted, so no confirmation opens for it. */
  const askToDelete = (role: RoleSummary) => {
    if (role.memberCount > 0) {
      toast({
        description: customText.deleteInUse.replace(
          "{n}",
          String(role.memberCount),
        ),
      });
      return;
    }
    setDeleting(role);
  };
  const copyOf = (catalog: RoleCatalog, role: RoleSummary): NewCustomRole => {
    const base = basePermissionsOf(catalog, role);
    const name = `${formatRoleLabel(role.name)}${customText.copySuffix}`;
    if (base === null) {
      return {
        ...BLANK,
        name,
        description: descriptions[role.name] ?? "",
        baseRole: role.id === "manage" ? "write" : role.id,
      };
    }
    return adjustmentsOf(catalog, role, name);
  };

  return (
    <AdminConsolePage>
      <div className="flex items-center gap-2">
        <h1 className="comet-title-l">{adminConsole.roles}</h1>
        <Button
          type="button"
          className="ml-auto"
          disabled={!data}
          onClick={() => open(BLANK)}
        >
          {customText.create}
        </Button>
      </div>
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
                  {role.kind === "BUILT_IN"
                    ? messages.builtIn
                    : messages.custom}
                </TableCell>
                <TableCell className="text-muted-slate">
                  {role.kind === "BUILT_IN"
                    ? descriptions[role.name]
                    : role.description}
                </TableCell>
                <TableCell>{baseLabelOf(role)}</TableCell>
                <TableCell>{role.memberCount}</TableCell>
                <TableCell>{role.workspaceCount}</TableCell>
                <TableCell className="whitespace-nowrap text-right">
                  {role.kind === "CUSTOM" && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() =>
                        data && open(adjustmentsOf(data, role), role)
                      }
                    >
                      {messages.edit}
                    </Button>
                  )}
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    onClick={() => data && open(copyOf(data, role))}
                  >
                    {messages.duplicate}
                  </Button>
                  {role.kind === "CUSTOM" && (
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => askToDelete(role)}
                    >
                      {customText.delete}
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
      {data && <PermissionMatrix catalog={data} />}
      {data && draft && (
        <CustomRoleDialog
          key={opened}
          catalog={data}
          draft={draft}
          onClose={() => setDraft(null)}
          listQueryKey={ROLES_QUERY_KEY}
          editing={
            editing
              ? { roleId: editing.id, memberCount: editing.memberCount }
              : undefined
          }
        />
      )}
      <DeleteCustomRoleDialog
        role={deleting}
        onClose={() => setDeleting(null)}
        listQueryKey={ROLES_QUERY_KEY}
      />
    </AdminConsolePage>
  );
};

export default AdminRolesPage;
