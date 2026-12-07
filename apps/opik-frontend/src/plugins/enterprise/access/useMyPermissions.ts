import { useQuery } from "@tanstack/react-query";

import { fetchMyPermissions } from "../api";

/** Whether the signed-in person holds `permission` in the workspace (rule 1); false until known. */
const useHasPermission = (workspaceName: string, permission: string) => {
  const { data } = useQuery({
    queryKey: ["enterprise", "my-permissions", workspaceName],
    queryFn: () => fetchMyPermissions(workspaceName),
    enabled: Boolean(workspaceName),
  });
  return data?.permissions.includes(permission) ?? false;
};

export default useHasPermission;
