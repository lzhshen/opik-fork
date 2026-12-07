import React, { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import dayjs from "dayjs";

import { Button } from "@/ui/button";
import { Tag } from "@/ui/tag";
import { useToast } from "@/ui/use-toast";
import { ServiceAccount, withdrawServiceAccount } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import RequestServiceAccountDialog from "./RequestServiceAccountDialog";

const formatLastUsed = (value: string | null) =>
  value ? dayjs(value).format("YYYY-MM-DD HH:mm") : "—";

type ServiceAccountsTabProps = {
  workspaceName: string;
  /** Where the list is kept, to refresh it after a change. */
  listQueryKey: readonly unknown[];
  /** The workspace's service accounts; null when the person may not manage them. */
  serviceAccounts: ServiceAccount[] | null | undefined;
  isPending: boolean;
};

/**
 * Access management's service accounts (US-SA-01, prototype `pSa()` / `saTable()`): what a service account is, that a
 * new one needs a platform admin's approval, and the workspace's list.
 */
const ServiceAccountsTab: React.FC<ServiceAccountsTabProps> = ({
  workspaceName,
  listQueryKey,
  serviceAccounts,
  isPending,
}) => {
  const { locale } = useLocale();
  const { serviceAccounts: messages } = useMessages();
  const [requesting, setRequesting] = useState(false);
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

  const rows = serviceAccounts ?? [];
  const columns = [
    messages.columnName,
    messages.columnRole,
    messages.columnPurpose,
    messages.columnKeys,
    messages.columnLastUsed,
    messages.columnStatus,
    messages.columnRequestedBy,
    "",
  ];

  return (
    <>
      <div
        role="note"
        className="comet-body-s my-4 rounded-md bg-muted px-4 py-3 text-muted-slate"
      >
        {messages.intro}
      </div>
      <div
        role="note"
        className="comet-body-s mb-4 rounded-md bg-[var(--tag-yellow-bg)] px-4 py-3 text-[var(--tag-yellow-text)]"
      >
        {messages.approvalNotice}
      </div>

      <div className="mb-3 flex justify-end">
        <Button type="button" onClick={() => setRequesting(true)}>
          {messages.request}
        </Button>
      </div>
      <RequestServiceAccountDialog
        open={requesting}
        onOpenChange={setRequesting}
        workspaceName={workspaceName}
        listQueryKey={listQueryKey}
      />

      <table className="comet-body-s w-full rounded-md border bg-background">
        <thead>
          <tr className="border-b text-left text-muted-slate">
            {columns.map((column, index) => (
              <th key={index} className="px-4 py-2 font-medium">
                {column}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((account) => (
            <tr key={account.id} className="border-b last:border-0">
              <td className="whitespace-nowrap px-4 py-2 font-medium">
                {account.name}
              </td>
              <td className="px-4 py-2">
                <Tag variant="gray">
                  {formatRoleLabel(account.roleName, locale)}
                </Tag>
              </td>
              <td className="min-w-48 px-4 py-2 text-muted-slate">
                {account.purpose || "—"}
              </td>
              <td className="px-4 py-2">{account.keyCount}</td>
              <td className="whitespace-nowrap px-4 py-2 text-muted-slate">
                {formatLastUsed(account.lastUsedAt)}
              </td>
              <td className="px-4 py-2">
                {account.status === "PENDING_APPROVAL" ? (
                  <Tag variant="yellow">{messages.pending}</Tag>
                ) : (
                  <Tag variant="green">{messages.active}</Tag>
                )}
              </td>
              <td className="whitespace-nowrap px-4 py-2 text-muted-slate">
                {account.requestedByName}
              </td>
              <td className="px-4 py-2 text-right">
                {account.status === "PENDING_APPROVAL" && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={withdrawal.isPending}
                    onClick={() => withdrawal.mutate(account.id)}
                  >
                    {messages.withdraw}
                  </Button>
                )}
              </td>
            </tr>
          ))}
          {!isPending && rows.length === 0 && (
            <tr>
              <td
                colSpan={columns.length}
                className="px-4 py-6 text-center text-muted-slate"
              >
                {messages.empty}
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </>
  );
};

export default ServiceAccountsTab;
