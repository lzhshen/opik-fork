import React from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { useToast } from "@/ui/use-toast";
import { EnterpriseUser, PlatformRole, changePlatformRole } from "../api";
import { useMessages } from "../i18n";

type PlatformRoleSelectProps = {
  user: EnterpriseUser;
  /** The row cannot be changed here: it is the person's own, or they are the last platform admin (rule 1). */
  locked: boolean;
  /** The user list to refresh once the role changed. */
  usersQueryKey: readonly unknown[];
};

const PLATFORM_ROLES: PlatformRole[] = ["PLATFORM_ADMIN", "MEMBER"];

/**
 * Someone's platform role in the admin console's users (prototype `aUsers()` select, handler `prole`, US-USR-02):
 * picking the other role grants or takes back platform admin at once and says so; a refusal says why and the select
 * keeps showing the role they still hold.
 */
const PlatformRoleSelect: React.FC<PlatformRoleSelectProps> = ({
  user,
  locked,
  usersQueryKey,
}) => {
  const { adminUsers: text } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const labelOf = (role: PlatformRole) =>
    role === "PLATFORM_ADMIN" ? text.platformAdmin : text.member;

  const changing = useMutation({
    mutationFn: (platformRole: PlatformRole) =>
      changePlatformRole(user.account, platformRole),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        toast({
          description:
            outcome.refused === "last-platform-admin"
              ? text.lastPlatformAdmin
              : text.platformRoleChangeFailed,
        });
        return;
      }
      toast({
        description: text.platformRoleChangedToast
          .replace("{name}", user.name)
          .replace("{role}", labelOf(outcome.changed.platformRole)),
      });
      await queryClient.invalidateQueries({ queryKey: usersQueryKey });
    },
    onError: () => toast({ description: text.platformRoleChangeFailed }),
  });

  return (
    <select
      className="rounded border bg-background px-2 py-1"
      aria-label={text.platformRoleOf.replace("{name}", user.name)}
      value={user.platformRole}
      disabled={locked || changing.isPending}
      title={locked ? text.anotherAdminMustChange : undefined}
      onChange={(event) => changing.mutate(event.target.value as PlatformRole)}
    >
      {PLATFORM_ROLES.map((role) => (
        <option key={role} value={role}>
          {labelOf(role)}
        </option>
      ))}
    </select>
  );
};

export default PlatformRoleSelect;
