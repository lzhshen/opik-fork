import React from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { useToast } from "@/ui/use-toast";
import { WorkspaceMember, changeMemberRole } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import { BUILT_IN_ROLES } from "./AddMembersDialog";

type MemberRoleSelectProps = {
  workspaceName: string;
  member: WorkspaceMember;
  /** The person's own row: their role cannot be changed here (rule 3). */
  self: boolean;
  /** The member list to refresh once the role changed. */
  membersQueryKey: readonly unknown[];
};

/**
 * A member's role in access management (prototype `pMembers()` select, handler `role`): picking another built-in role
 * changes it at once and says so; a refusal says why and the select keeps showing the role they still hold. Custom
 * roles arrive with US-ROLE-04.
 */
const MemberRoleSelect: React.FC<MemberRoleSelectProps> = ({
  workspaceName,
  member,
  self,
  membersQueryKey,
}) => {
  const { memberChanges: text } = useMessages();
  const { locale } = useLocale();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const name = member.name ?? member.account;

  const changing = useMutation({
    mutationFn: (roleId: string) =>
      changeMemberRole(workspaceName, member.account, roleId),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        toast({
          description:
            outcome.refused === "last-manager"
              ? text.lastManager
              : text.changeFailed,
        });
        return;
      }
      toast({
        description: text.roleChangedToast
          .replace("{name}", name)
          .replace(
            "{role}",
            formatRoleLabel(outcome.changed.roleName, locale),
          ),
      });
      await queryClient.invalidateQueries({ queryKey: membersQueryKey });
    },
    onError: () => toast({ description: text.changeFailed }),
  });

  return (
    <select
      className="rounded border bg-background px-2 py-1"
      aria-label={text.roleOf.replace("{name}", name)}
      value={member.roleId}
      disabled={self || changing.isPending}
      title={self ? text.cannotChangeOwnRole : undefined}
      onChange={(event) => changing.mutate(event.target.value)}
    >
      {BUILT_IN_ROLES.map((role) => (
        <option key={role.id} value={role.id}>
          {formatRoleLabel(role.name, locale)}
        </option>
      ))}
    </select>
  );
};

export default MemberRoleSelect;
