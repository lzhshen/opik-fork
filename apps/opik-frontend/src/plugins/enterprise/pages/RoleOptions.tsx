import React from "react";
import { useQuery } from "@tanstack/react-query";

import { AssignableRole, fetchAssignableRoles } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import { BUILT_IN_ROLES } from "./AddMembersDialog";

/** Every workspace's role choices; deleting a custom role refreshes them all. */
export const ASSIGNABLE_ROLES_QUERY_KEY = ["enterprise", "assignable-roles"];

/**
 * The custom roles a manager may give a member here (US-ROLE-04); none while they load or when the person may not
 * manage members, so the selects keep offering the four default roles.
 */
export const useCustomRoles = (workspaceName: string): AssignableRole[] => {
  const { data } = useQuery({
    queryKey: [...ASSIGNABLE_ROLES_QUERY_KEY, workspaceName],
    queryFn: () => fetchAssignableRoles(workspaceName),
    enabled: Boolean(workspaceName),
  });
  return (data ?? []).filter(({ kind }) => kind === "CUSTOM");
};

/**
 * A role select's options (prototype `roleOptions()`): the four default roles in the person's language, then a
 * 自定义角色 / Custom roles group with each custom role's name as typed (rule 8); no group when there are none.
 */
const RoleOptions: React.FC<{ customRoles: AssignableRole[] }> = ({
  customRoles,
}) => {
  const { addMembers: text } = useMessages();
  const { locale } = useLocale();
  return (
    <>
      {BUILT_IN_ROLES.map(({ id, name }) => (
        <option key={id} value={id}>
          {formatRoleLabel(name, locale)}
        </option>
      ))}
      {customRoles.length > 0 && (
        <optgroup label={text.customRolesGroup}>
          {customRoles.map(({ id, name }) => (
            <option key={id} value={id}>
              {name}
            </option>
          ))}
        </optgroup>
      )}
    </>
  );
};

export default RoleOptions;
