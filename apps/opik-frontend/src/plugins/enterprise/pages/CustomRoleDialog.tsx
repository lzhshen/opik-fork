import React, { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { Input } from "@/ui/input";
import { Label } from "@/ui/label";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { Tag } from "@/ui/tag";
import { useToast } from "@/ui/use-toast";
import {
  CreateCustomRoleRefusal,
  NewCustomRole,
  RoleCatalog,
  RoleSummary,
  createCustomRole,
  reviseCustomRole,
} from "../api";
import { formatRoleLabel, messagesOf, useMessages } from "../i18n";

/** A custom role starts from one of these, never from Manage (rule 6). */
export const BASE_ROLE_IDS = ["write", "annotate", "read"];

/** The default roles' names in both languages: no custom role may take one (rule 6). */
const BUILT_IN_NAMES = (["zh", "en"] as const).flatMap((locale) =>
  Object.entries(messagesOf(locale).roles).flat(),
);

type CustomRoleDialogProps = {
  catalog: RoleCatalog;
  /** What the dialog opens with: blank for 创建自定义角色, prefilled for 复制 and 编辑. */
  draft: NewCustomRole;
  /** The custom role being edited and how many members hold it; absent when creating one. */
  editing?: { roleId: string; memberCount: number };
  onClose: () => void;
  /** The list to refresh once the role is saved. */
  listQueryKey: readonly unknown[];
};

/**
 * 创建自定义角色 and 编辑自定义角色 (prototype modal `role`, action `doSaveRole`, handlers `roleBase` and `perm`): a name, a base role
 * of Write, Annotate or Read and a tick per permission name. A tick that differs from the base role is marked 新增 or
 * 移除; switching the base role clears them. The four "workspace management" names cannot be ticked (`LOCKED`).
 * Editing a role members hold warns that their permissions change as soon as it is saved (US-ROLE-03); a role
 * keeps its own name without it counting as taken.
 */
const CustomRoleDialog: React.FC<CustomRoleDialogProps> = ({
  catalog,
  draft,
  onClose,
  listQueryKey,
  editing,
}) => {
  const {
    customRoles: text,
    adminRoles: groupNames,
    permissions: displayNames,
  } = useMessages();
  const groups: Record<string, string> = groupNames;
  const names: Record<string, string> = displayNames;
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [name, setName] = useState(draft.name);
  const [description, setDescription] = useState(draft.description);
  const [baseRole, setBaseRole] = useState(draft.baseRole);
  const [overrides, setOverrides] = useState<Record<string, boolean>>(() =>
    Object.fromEntries([
      ...draft.added.map((permission) => [permission, true]),
      ...draft.removed.map((permission) => [permission, false]),
    ]),
  );
  const [refusal, setRefusal] = useState<CreateCustomRoleRefusal | null>(null);

  const refusalNotice: Record<CreateCustomRoleRefusal, string> = {
    "name-required": text.nameRequired,
    "name-taken": text.nameTaken,
    "name-too-long": text.nameTooLong,
    failed: text.saveFailed,
  };

  const base = catalog.roles.find(({ id }) => id === baseRole);
  const baseHolds = (permission: string) =>
    base?.permissions.includes(permission) ?? false;
  const holds = (permission: string) =>
    permission in overrides ? overrides[permission] : baseHolds(permission);

  const tick = (permission: string, allowed: boolean) =>
    setOverrides((current) => {
      const next = { ...current };
      if (allowed === baseHolds(permission)) delete next[permission];
      else next[permission] = allowed;
      return next;
    });

  const changed = (allowed: boolean) =>
    catalog.permissions
      .map((permission) => permission.name)
      .filter((permission) => overrides[permission] === allowed);

  const saving = useMutation({
    mutationFn: (): Promise<
      | { created: RoleSummary }
      | { revised: RoleSummary }
      | { refused: CreateCustomRoleRefusal }
    > => {
      const saved = {
        name: name.trim(),
        description: description.trim(),
        baseRole,
        added: changed(true),
        removed: changed(false),
      };
      return editing
        ? reviseCustomRole(editing.roleId, saved)
        : createCustomRole(saved);
    },
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        setRefusal(outcome.refused);
        return;
      }
      toast({ description: text.saved });
      onClose();
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => setRefusal("failed"),
  });

  const save = () => {
    const trimmed = name.trim();
    if (!trimmed) {
      setRefusal("name-required");
      return;
    }
    if (
      BUILT_IN_NAMES.includes(trimmed) ||
      catalog.roles.some(
        (role) => role.name === trimmed && role.id !== editing?.roleId,
      )
    ) {
      setRefusal("name-taken");
      return;
    }
    setRefusal(null);
    saving.mutate();
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{editing ? text.edit : text.create}</DialogTitle>
        </DialogHeader>
        <div className="flex items-start gap-3">
          <div className="flex grow flex-col gap-1.5">
            <Label htmlFor="custom-role-name">{text.name}</Label>
            <Input
              id="custom-role-name"
              value={name}
              maxLength={64}
              placeholder={text.namePlaceholder}
              onChange={(event) => setName(event.target.value)}
            />
          </div>
          <div className="flex w-44 flex-col gap-1.5">
            <Label htmlFor="custom-role-base">{text.baseRole}</Label>
            <select
              id="custom-role-base"
              className="h-10 rounded border bg-background px-2"
              value={baseRole}
              onChange={(event) => {
                setBaseRole(event.target.value);
                setOverrides({});
              }}
            >
              {BASE_ROLE_IDS.map((id) => {
                const role = catalog.roles.find((each) => each.id === id);
                return (
                  <option key={id} value={id}>
                    {formatRoleLabel(role?.name ?? id)}
                  </option>
                );
              })}
            </select>
          </div>
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="custom-role-description">{text.description}</Label>
          <Input
            id="custom-role-description"
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
        </div>
        {editing && editing.memberCount > 0 && (
          <p className="comet-body-s rounded bg-warning-box-bg px-4 py-3 text-warning-box-text">
            {text.inUse.replace("{n}", String(editing.memberCount))}
          </p>
        )}
        <Table aria-label={text.permission}>
          <TableHeader>
            <TableRow>
              <TableHead>{text.permission}</TableHead>
              <TableHead className="w-20 text-center">{text.allow}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {catalog.permissions.map((permission, index) => {
              const locked = permission.managementOnly;
              const allowed = holds(permission.name);
              const differs = !locked && allowed !== baseHolds(permission.name);
              return (
                <React.Fragment key={permission.name}>
                  {permission.group !==
                    catalog.permissions[index - 1]?.group && (
                    <TableRow className="bg-muted">
                      <TableHead
                        scope="row"
                        colSpan={2}
                        className="comet-body-xs-accented h-8 text-muted-slate"
                      >
                        {groups[permission.group]}
                      </TableHead>
                    </TableRow>
                  )}
                  <TableRow>
                    <TableCell>
                      {names[permission.name]}{" "}
                      <span className="comet-body-xs font-mono text-muted-slate">
                        {permission.own
                          ? `${permission.name} *`
                          : permission.name}
                      </span>{" "}
                      {locked && (
                        <Tag variant="gray">{text.managementOnly}</Tag>
                      )}
                      {differs && (
                        <Tag variant={allowed ? "green" : "red"}>
                          {allowed ? text.added : text.removed}
                        </Tag>
                      )}
                    </TableCell>
                    <TableCell className="text-center">
                      <input
                        type="checkbox"
                        aria-label={names[permission.name]}
                        checked={allowed && !locked}
                        disabled={locked}
                        onChange={(event) =>
                          tick(permission.name, event.target.checked)
                        }
                      />
                    </TableCell>
                  </TableRow>
                </React.Fragment>
              );
            })}
          </TableBody>
        </Table>
        {refusal && (
          <p role="alert" className="comet-body-s text-destructive">
            {refusalNotice[refusal]}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {text.cancel}
          </Button>
          <Button type="button" onClick={save} disabled={saving.isPending}>
            {text.save}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default CustomRoleDialog;
