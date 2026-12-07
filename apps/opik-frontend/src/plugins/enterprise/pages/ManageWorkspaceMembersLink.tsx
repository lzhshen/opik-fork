import React from "react";
import { Link } from "@tanstack/react-router";

import { useMessages } from "../i18n";

type ManageWorkspaceMembersLinkProps = {
  workspaceName: string;
};

/**
 * From the admin console's details of a workspace, straight into that workspace's 访问管理 → 成员 (prototype
 * `openWs`, US-WS-05): the platform admin manages its members there as Manage, without being one of them.
 */
const ManageWorkspaceMembersLink: React.FC<ManageWorkspaceMembersLinkProps> = ({
  workspaceName,
}) => {
  const { platformAdmin } = useMessages();

  return (
    <Link
      to="/$workspaceName/access"
      params={{ workspaceName }}
      className="comet-body-xs text-primary-hover hover:underline"
    >
      {platformAdmin.manageMembers}
    </Link>
  );
};

export default ManageWorkspaceMembersLink;
