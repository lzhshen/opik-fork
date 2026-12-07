import React from "react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";

import { Button } from "@/ui/button";
import { Tag } from "@/ui/tag";
import { fetchServiceAccountSummary } from "../api";
import { useMessages } from "../i18n";
import { ADMIN_SERVICE_ACCOUNTS_PATH } from "../landing";
import AdminConsolePage from "./AdminConsolePage";

/** The admin console's overview (prototype `aOverview()`, US-ADM-01): where a platform admin lands. */
const AdminOverviewPage: React.FC = () => {
  const { adminConsole, adminOverview: messages } = useMessages();
  const navigate = useNavigate();
  const { data: serviceAccounts } = useQuery({
    queryKey: ["enterprise", "admin-overview", "service-accounts"],
    queryFn: fetchServiceAccountSummary,
  });
  const pending = serviceAccounts?.pendingApprovalCount ?? 0;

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
        <ul className="mt-2 flex flex-col gap-2">
          {pending > 0 && (
            <li className="flex items-center gap-3">
              <Tag variant="yellow">{messages.pendingTag}</Tag>
              <span className="comet-body-s grow">
                {messages.pendingRequests.replace("{count}", String(pending))}
              </span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => navigate({ to: ADMIN_SERVICE_ACCOUNTS_PATH })}
              >
                {messages.review}
              </Button>
            </li>
          )}
        </ul>
      </section>
    </AdminConsolePage>
  );
};

export default AdminOverviewPage;
