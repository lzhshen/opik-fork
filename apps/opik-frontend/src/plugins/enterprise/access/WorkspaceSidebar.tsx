import React from "react";
import { ShieldCheck } from "lucide-react";

import { useActiveWorkspaceName } from "@/store/AppStore";
import SidebarMenuItem, {
  MENU_ITEM_TYPE,
} from "@/v2/layout/SideBar/MenuItem/SidebarMenuItem";
import WorkspaceSidebarContent from "@/v2/layout/SideBar/WorkspaceSidebarContent";
import { useMessages } from "../i18n";
import useHasPermission from "./useMyPermissions";

/** Opik's project pages keep their own menu. */
const PROJECT_PAGE = /^\/[^/]+\/projects\/[^/]+/;

export const isWorkspaceMenuPage = (pathname: string) =>
  !PROJECT_PAGE.test(pathname);

/**
 * The workspace's left menu: Opik's menu plus 「访问管理」 for whoever holds `member_manage` there (rule 1), so
 * nobody is offered a page they would be refused.
 */
const WorkspaceSidebar: React.FC<{ expanded: boolean }> = ({ expanded }) => {
  const workspaceName = useActiveWorkspaceName();
  const canManageMembers = useHasPermission(workspaceName, "member_manage");
  const { access } = useMessages();

  return (
    <>
      <WorkspaceSidebarContent expanded={expanded} />
      {canManageMembers && (
        <ul className="flex flex-col pt-2">
          <SidebarMenuItem
            expanded={expanded}
            item={{
              id: "enterprise-access",
              type: MENU_ITEM_TYPE.router,
              path: "/$workspaceName/access",
              icon: ShieldCheck,
              label: access.title,
            }}
          />
        </ul>
      )}
    </>
  );
};

export default WorkspaceSidebar;
