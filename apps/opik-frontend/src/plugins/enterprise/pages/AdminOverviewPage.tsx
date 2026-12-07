import React from "react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";

import { Button } from "@/ui/button";
import { Tag, TagProps } from "@/ui/tag";
import { fetchServiceAccountSummary, fetchWorkspaceSummary } from "../api";
import { useMessages } from "../i18n";
import { ADMIN_SERVICE_ACCOUNTS_PATH, ADMIN_WORKSPACES_PATH } from "../landing";
import AdminConsolePage from "./AdminConsolePage";

type ToDo = {
  key: string;
  tag: string;
  tagVariant: TagProps["variant"];
  text: string;
  path: string;
};

/** The admin console's overview (prototype `aOverview()`, US-ADM-01): where a platform admin lands. */
const AdminOverviewPage: React.FC = () => {
  const { adminConsole, adminOverview: messages } = useMessages();
  const navigate = useNavigate();
  const { data: workspaces, isPending: workspacesPending } = useQuery({
    queryKey: ["enterprise", "admin-overview", "workspaces"],
    queryFn: fetchWorkspaceSummary,
  });
  const { data: serviceAccounts, isPending: serviceAccountsPending } =
    useQuery({
    queryKey: ["enterprise", "admin-overview", "service-accounts"],
    queryFn: fetchServiceAccountSummary,
    });

  const pending = serviceAccounts?.pendingApprovalCount ?? 0;
  const withoutManager = workspaces?.workspacesWithoutManager ?? [];
  const toDos: ToDo[] = [];
  if (pending > 0) {
    toDos.push({
      key: "pending",
      tag: messages.pendingTag,
      tagVariant: "yellow",
      text: messages.pendingRequests.replace("{count}", String(pending)),
      path: ADMIN_SERVICE_ACCOUNTS_PATH,
    });
  }
  if (withoutManager.length > 0) {
    toDos.push({
      key: "without-manager",
      tag: messages.attentionTag,
      tagVariant: "red",
      text: messages.workspacesWithoutManager
        .replace("{count}", String(withoutManager.length))
        .replace("{names}", withoutManager.join(messages.nameSeparator)),
      path: ADMIN_WORKSPACES_PATH,
    });
  }

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.overview}</h1>
      <section
        aria-labelledby="admin-overview-to-do"
        className="rounded border px-4 py-3"
      >
        <h2 id="admin-overview-to-do" className="comet-title-s">
          {messages.toDo}
        </h2>
        {toDos.length === 0 && !workspacesPending && !serviceAccountsPending && (
          <p className="comet-body-s mt-2 text-muted-slate">
            {messages.nothingToDo}
          </p>
        )}
        <ul className="mt-2 flex flex-col gap-2">
          {toDos.map(({ key, tag, tagVariant, text, path }) => (
            <li key={key} className="flex items-center gap-3">
              <Tag variant={tagVariant}>{tag}</Tag>
              <span className="comet-body-s grow">{text}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => navigate({ to: path })}
              >
                {messages.review}
              </Button>
            </li>
          ))}
        </ul>
      </section>
    </AdminConsolePage>
  );
};

export default AdminOverviewPage;
