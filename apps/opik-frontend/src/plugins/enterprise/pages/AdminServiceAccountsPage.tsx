import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import { ServiceAccount, fetchAllServiceAccounts } from "../api";
import { useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";
import DeleteServiceAccountButton from "./DeleteServiceAccountButton";
import ManageKeysButton from "./ManageKeysButton";
import ReviewServiceAccountDialog from "./ReviewServiceAccountDialog";
import ServiceAccountsTable from "./ServiceAccountsTable";

export const ALL_SERVICE_ACCOUNTS_QUERY_KEY = [
  "enterprise",
  "admin-service-accounts",
];

/**
 * The admin console's service accounts (prototype `aSa()`, US-SA-02, US-SA-05): every workspace's, those waiting for
 * approval first, each reviewed here; those in effect can be deleted here.
 */
const AdminServiceAccountsPage: React.FC = () => {
  const { adminConsole, adminServiceAccounts: messages } = useMessages();
  const [reviewing, setReviewing] = useState<ServiceAccount | null>(null);
  const { data, isPending } = useQuery({
    queryKey: ALL_SERVICE_ACCOUNTS_QUERY_KEY,
    queryFn: fetchAllServiceAccounts,
  });

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.serviceAccounts}</h1>
      <p className="comet-body-s rounded border bg-muted px-4 py-3 text-muted-slate">
        {messages.intro}
      </p>
      {data === null ? (
        <p role="alert" className="comet-body-s text-destructive">
          {messages.listUnavailable}
        </p>
      ) : (
        <ServiceAccountsTable
          serviceAccounts={data ?? []}
          isPending={isPending}
          showWorkspace
          actionsOf={(account) =>
            account.status === "PENDING_APPROVAL" ? (
              <Button
                type="button"
                size="sm"
                onClick={() => setReviewing(account)}
              >
                {messages.review}
              </Button>
            ) : (
              <>
                <ManageKeysButton
                  serviceAccount={account}
                  listQueryKey={ALL_SERVICE_ACCOUNTS_QUERY_KEY}
                />{" "}
                <DeleteServiceAccountButton
                  serviceAccount={account}
                  listQueryKey={ALL_SERVICE_ACCOUNTS_QUERY_KEY}
                  anyWorkspace
                />
              </>
            )
          }
        />
      )}
      <ReviewServiceAccountDialog
        serviceAccount={reviewing}
        onClose={() => setReviewing(null)}
        listQueryKey={ALL_SERVICE_ACCOUNTS_QUERY_KEY}
      />
    </AdminConsolePage>
  );
};

export default AdminServiceAccountsPage;
