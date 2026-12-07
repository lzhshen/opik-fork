import React from "react";
import dayjs from "dayjs";

import { Tag } from "@/ui/tag";
import { ServiceAccount } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";

const formatLastUsed = (value: string | null) =>
  value ? dayjs(value).format("YYYY-MM-DD HH:mm") : "—";

type ServiceAccountsTableProps = {
  serviceAccounts: ServiceAccount[];
  /** Whether the list is still loading, so "no service accounts yet" is not shown meanwhile. */
  isPending: boolean;
  /** The admin console lists every workspace's, with one more column for the workspace. */
  showWorkspace?: boolean;
  /** The buttons at the end of a row; without them the list is read-only and has no column for them. */
  actionsOf?: (serviceAccount: ServiceAccount) => React.ReactNode;
};

/**
 * A list of service accounts (prototype `saTable()`): name, role, purpose, number of keys, last use, status and who
 * applied, as access management and the admin console both show it.
 */
const ServiceAccountsTable: React.FC<ServiceAccountsTableProps> = ({
  serviceAccounts,
  isPending,
  showWorkspace = false,
  actionsOf,
}) => {
  const { locale } = useLocale();
  const {
    serviceAccounts: messages,
    adminServiceAccounts,
    archiveWorkspace,
  } = useMessages();
  const columns = [
    messages.columnName,
    ...(showWorkspace ? [adminServiceAccounts.columnWorkspace] : []),
    messages.columnRole,
    messages.columnPurpose,
    messages.columnKeys,
    messages.columnLastUsed,
    messages.columnStatus,
    messages.columnRequestedBy,
    ...(actionsOf ? [""] : []),
  ];

  return (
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
        {serviceAccounts.map((account) => (
          <tr key={account.id} className="border-b last:border-0">
            <td className="whitespace-nowrap px-4 py-2 font-medium">
              {account.name}
            </td>
            {showWorkspace && (
              <td className="whitespace-nowrap px-4 py-2">
                {account.workspaceName}
              </td>
            )}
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
              {account.workspaceArchived ? (
                <Tag variant="gray">
                  {archiveWorkspace.workspaceArchivedStatus}
                </Tag>
              ) : account.status === "PENDING_APPROVAL" ? (
                <Tag variant="yellow">{messages.pending}</Tag>
              ) : (
                <Tag variant="green">{messages.active}</Tag>
              )}
            </td>
            <td className="whitespace-nowrap px-4 py-2 text-muted-slate">
              {account.requestedByName}
            </td>
            {actionsOf && (
              <td className="whitespace-nowrap px-4 py-2 text-right">
                {actionsOf(account)}
              </td>
            )}
          </tr>
        ))}
        {!isPending && serviceAccounts.length === 0 && (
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
  );
};

export default ServiceAccountsTable;
