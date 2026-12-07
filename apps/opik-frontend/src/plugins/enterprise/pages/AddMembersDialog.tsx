import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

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
import { Tag } from "@/ui/tag";
import { useToast } from "@/ui/use-toast";
import {
  AddMembersRefusal,
  DirectoryEmployee,
  WorkspaceMember,
  addWorkspaceMembers,
  searchEmployees,
} from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";

/** The built-in roles, in the prototype's order; custom roles arrive with US-ROLE-04. Write is the default. */
export const BUILT_IN_ROLES = [
  { id: "manage", name: "Manage", describe: "describeManage" },
  { id: "write", name: "Write", describe: "describeWrite" },
  { id: "annotate", name: "Annotate", describe: "describeAnnotate" },
  { id: "read", name: "Read", describe: "describeRead" },
] as const;

type BuiltInRole = (typeof BUILT_IN_ROLES)[number];

const DEFAULT_ROLE: BuiltInRole = BUILT_IN_ROLES[1];

type AddMembersDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  workspaceName: string;
  /** Who already belongs here: shown as such and not pickable. */
  members: WorkspaceMember[];
  /** The member list to refresh once people are added. */
  membersQueryKey: readonly unknown[];
};

/**
 * Access management's "Add members" dialog (prototype modal `add`, actions `pick` / `doAdd`): employees found in the
 * directory are picked, possibly across several searches, and join with one shared role. Members and platform admins
 * cannot be picked; people who never signed in are marked but can be.
 */
const AddMembersDialog: React.FC<AddMembersDialogProps> = ({
  open,
  onOpenChange,
  workspaceName,
  members,
  membersQueryKey,
}) => {
  const { addMembers: text } = useMessages();
  const { locale } = useLocale();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [keyword, setKeyword] = useState("");
  const [picked, setPicked] = useState<string[]>([]);
  const [role, setRole] = useState<BuiltInRole>(DEFAULT_ROLE);
  const [refusal, setRefusal] = useState<AddMembersRefusal | null>(null);

  const trimmed = keyword.trim();
  const { data: found } = useQuery({
    queryKey: ["enterprise", "directory-employees", trimmed],
    queryFn: () => searchEmployees(trimmed),
    enabled: open && trimmed !== "",
  });
  const directoryUnavailable =
    found === "unavailable" || refusal === "directory-unavailable";

  const refusalNotice: Record<AddMembersRefusal, string> = {
    "already-a-member": text.refusedAlreadyMember,
    "not-admissible": text.refusedNotAdmissible,
    "directory-unavailable": text.directoryUnavailable,
    failed: text.addFailed,
  };

  const close = () => {
    setKeyword("");
    setPicked([]);
    setRole(DEFAULT_ROLE);
    setRefusal(null);
    onOpenChange(false);
  };

  const adding = useMutation({
    mutationFn: () => addWorkspaceMembers(workspaceName, picked, role.id),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        setRefusal(outcome.refused);
        return;
      }
      toast({
        description: text.addedToast
          .replace("{count}", String(outcome.added.length))
          .replace("{role}", formatRoleLabel(role.name, locale)),
      });
      close();
      await queryClient.invalidateQueries({ queryKey: membersQueryKey });
    },
    onError: () => setRefusal("failed"),
  });

  const toggle = (account: string) =>
    setPicked((current) =>
      current.includes(account)
        ? current.filter((picked) => picked !== account)
        : [...current, account],
    );

  const statusOf = (employee: DirectoryEmployee) => {
    const member = members.find(
      (candidate) => candidate.account === employee.account,
    );
    if (member) {
      return {
        pickable: false,
        tag: (
          <Tag variant="gray">
            {text.alreadyMember.replace(
              "{role}",
              formatRoleLabel(member.roleName, locale),
            )}
          </Tag>
        ),
      };
    }
    if (employee.platformAdmin) {
      return {
        pickable: false,
        tag: <Tag variant="primary">{text.platformAdmin}</Tag>,
      };
    }
    return {
      pickable: true,
      tag: employee.neverSignedIn ? (
        <Tag variant="yellow">{text.neverSignedIn}</Tag>
      ) : null,
    };
  };

  const count = picked.length;
  const submitLabel =
    count === 0
      ? text.submitNone
      : count === 1
        ? text.submitOne
        : text.submitMany.replace("{count}", String(count));

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => (next ? onOpenChange(true) : close())}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>
            {text.title.replace("{workspace}", workspaceName)}
          </DialogTitle>
        </DialogHeader>
        <Input
          value={keyword}
          placeholder={text.searchPlaceholder}
          onChange={(event) => setKeyword(event.target.value)}
        />
        {directoryUnavailable ? (
          <p role="alert" className="comet-body-s text-destructive">
            {text.directoryUnavailable}
          </p>
        ) : (
          trimmed !== "" &&
          found !== undefined &&
          (found.length === 0 ? (
            <p className="comet-body-s px-2 py-3 text-center text-muted-slate">
              {text.noEmployees}
            </p>
          ) : (
            <ul className="max-h-60 overflow-y-auto rounded border">
              {found.map((employee) => {
                const { pickable, tag } = statusOf(employee);
                return (
                  <li key={employee.account}>
                    <label
                      className={`flex items-center gap-3 px-3 py-2 ${
                        pickable
                          ? "cursor-pointer hover:bg-muted"
                          : "opacity-60"
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={picked.includes(employee.account)}
                        disabled={!pickable}
                        onChange={() => toggle(employee.account)}
                      />
                      <span className="flex grow flex-col">
                        <span className="comet-body-s-accented">
                          {employee.name}
                        </span>
                        <span className="comet-body-xs text-muted-slate">
                          {employee.account} · {employee.department}
                        </span>
                      </span>
                      {tag}
                    </label>
                  </li>
                );
              })}
            </ul>
          ))
        )}
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="add-members-role">{text.role}</Label>
          <select
            id="add-members-role"
            className="comet-body-s h-8 rounded-md border bg-background px-2"
            value={role.id}
            onChange={(event) =>
              setRole(
                BUILT_IN_ROLES.find(({ id }) => id === event.target.value) ??
                  DEFAULT_ROLE,
              )
            }
          >
            {BUILT_IN_ROLES.map(({ id, name }) => (
              <option key={id} value={id}>
                {formatRoleLabel(name, locale)}
              </option>
            ))}
          </select>
          <p className="comet-body-xs text-muted-slate">
            {text[role.describe]}
          </p>
        </div>
        {refusal && refusal !== "directory-unavailable" && (
          <p role="alert" className="comet-body-s text-destructive">
            {refusalNotice[refusal]}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={close}>
            {text.cancel}
          </Button>
          <Button
            type="button"
            onClick={() => {
              setRefusal(null);
              adding.mutate();
            }}
            disabled={count === 0 || directoryUnavailable || adding.isPending}
          >
            {submitLabel}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default AddMembersDialog;
