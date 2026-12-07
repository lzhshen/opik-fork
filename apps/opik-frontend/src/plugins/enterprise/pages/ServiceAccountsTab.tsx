import React, { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import { useToast } from "@/ui/use-toast";
import {
  AddedServiceAccount,
  ServiceAccount,
  withdrawServiceAccount,
} from "../api";
import { useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import DeleteServiceAccountButton from "./DeleteServiceAccountButton";
import ManageKeysButton from "./ManageKeysButton";
import ManageKeysDialog from "./ManageKeysDialog";
import RequestServiceAccountDialog from "./RequestServiceAccountDialog";
import ServiceAccountsTable from "./ServiceAccountsTable";

type ServiceAccountsTabProps = {
  workspaceName: string;
  /** Where the list is kept, to refresh it after a change. */
  listQueryKey: readonly unknown[];
  /** The workspace's service accounts; null when the person may not manage them. */
  serviceAccounts: ServiceAccount[] | null | undefined;
  isPending: boolean;
};

/**
 * Access management's service accounts (US-SA-01, US-SA-03, US-SA-05, prototype `pSa()` / `saTable()`): what a service account
 * is, that a manager's new one needs a platform admin's approval, and the workspace's list. A platform admin creates
 * one in effect instead and is shown its first key at once.
 */
const ServiceAccountsTab: React.FC<ServiceAccountsTabProps> = ({
  workspaceName,
  listQueryKey,
  serviceAccounts,
  isPending,
}) => {
  const { serviceAccounts: messages } = useMessages();
  const [requesting, setRequesting] = useState(false);
  const [created, setCreated] = useState<AddedServiceAccount | null>(null);
  const createsDirectly = usePrincipal()?.platformRole === "PLATFORM_ADMIN";
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const withdrawal = useMutation({
    mutationFn: (id: string) => withdrawServiceAccount(workspaceName, id),
    onSuccess: async (withdrawn) => {
      toast({
        description: withdrawn ? messages.withdrawnToast : messages.failed,
      });
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => toast({ description: messages.failed }),
  });

  if (!isPending && serviceAccounts === null) {
    return (
      <p className="comet-body-s mt-6 text-muted-slate">{messages.noAccess}</p>
    );
  }

  return (
    <>
      <div
        role="note"
        className="comet-body-s my-4 rounded-md bg-muted px-4 py-3 text-muted-slate"
      >
        {messages.intro}
      </div>
      {!createsDirectly && (
        <div
          role="note"
          className="comet-body-s mb-4 rounded-md bg-[var(--tag-yellow-bg)] px-4 py-3 text-[var(--tag-yellow-text)]"
        >
          {messages.approvalNotice}
        </div>
      )}

      <div className="mb-3 flex justify-end">
        <Button type="button" onClick={() => setRequesting(true)}>
          {createsDirectly ? messages.create : messages.request}
        </Button>
      </div>
      <RequestServiceAccountDialog
        open={requesting}
        onOpenChange={setRequesting}
        workspaceName={workspaceName}
        listQueryKey={listQueryKey}
        creates={createsDirectly}
        onCreated={setCreated}
      />
      <ManageKeysDialog
        serviceAccount={created}
        initialSecret={created?.initialKey?.secret ?? null}
        onClose={() => setCreated(null)}
        listQueryKey={listQueryKey}
      />

      <ServiceAccountsTable
        serviceAccounts={serviceAccounts ?? []}
        isPending={isPending}
        actionsOf={(account) =>
          account.status === "PENDING_APPROVAL" ? (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              disabled={withdrawal.isPending}
              onClick={() => withdrawal.mutate(account.id)}
            >
              {messages.withdraw}
            </Button>
          ) : (
            <>
              <ManageKeysButton
                serviceAccount={account}
                listQueryKey={listQueryKey}
              />{" "}
              <DeleteServiceAccountButton
                serviceAccount={account}
                listQueryKey={listQueryKey}
              />
            </>
          )
        }
      />
    </>
  );
};

export default ServiceAccountsTab;
