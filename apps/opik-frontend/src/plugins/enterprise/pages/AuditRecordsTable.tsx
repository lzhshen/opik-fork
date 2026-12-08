import React, { useState } from "react";

import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { AuditRecord, WorkspaceAuditRecord } from "../api";
import { useLocale, useMessages } from "../i18n";
import AuditRecordDialog from "./AuditRecordDialog";
import { formatDateTime } from "./AdminUsersPage";

const NOT_AVAILABLE = "—";

/**
 * Audit records newest first, a row opening its details (prototype `auditTable(list, full)`). The audit log shows
 * every column; a workspace's own records (`full` off) leave out the workspace and the source IP, which its managers
 * never get.
 */
const AuditRecordsTable: React.FC<
  | { records: AuditRecord[]; full: true }
  | { records: WorkspaceAuditRecord[]; full: false }
> = ({ records, full }) => {
  const { adminAudit: messages } = useMessages();
  const { locale } = useLocale();
  const [opened, setOpened] = useState<
    AuditRecord | WorkspaceAuditRecord | null
  >(null);
  const columns = [
    messages.time,
    messages.actor,
    messages.category,
    messages.action,
    messages.target,
    ...(full ? [messages.workspace, messages.sourceIp] : []),
    messages.result,
  ];

  return (
    <>
      <Table>
        <TableHeader>
          <TableRow>
            {columns.map((column) => (
              <TableHead key={column}>{column}</TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          {records.length === 0 ? (
            <TableRow>
              <TableCell
                colSpan={columns.length}
                className="py-6 text-center text-muted-slate"
              >
                {messages.noRecords}
              </TableCell>
            </TableRow>
          ) : (
            records.map((record) => (
              <TableRow
                key={record.recordCode}
                className="cursor-pointer"
                tabIndex={0}
                onClick={() => setOpened(record)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") setOpened(record);
                }}
              >
                <TableCell className="whitespace-nowrap text-muted-slate">
                  {formatDateTime(record.occurredAt)}
                </TableCell>
                <TableCell className="whitespace-nowrap">
                  {record.actor}
                </TableCell>
                <TableCell>
                  <span className="comet-body-xs rounded bg-muted px-1.5 py-0.5">
                    {messages[record.category]}
                  </span>
                </TableCell>
                <TableCell>{record.action[locale]}</TableCell>
                <TableCell>{record.target ?? NOT_AVAILABLE}</TableCell>
                {full && (
                  <>
                    <TableCell>
                      {record.workspaceName ?? NOT_AVAILABLE}
                    </TableCell>
                    <TableCell className="font-mono text-muted-slate">
                      {(record as AuditRecord).sourceIp ?? NOT_AVAILABLE}
                    </TableCell>
                  </>
                )}
                <TableCell>
                  {record.result === "SUCCESS" ? (
                    <span className="comet-body-xs rounded bg-green-100 px-1.5 py-0.5 text-green-800">
                      {messages.success}
                    </span>
                  ) : (
                    <span className="comet-body-xs rounded bg-destructive/10 px-1.5 py-0.5 text-destructive">
                      {messages.failure}
                    </span>
                  )}
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
      <AuditRecordDialog record={opened} onClose={() => setOpened(null)} />
    </>
  );
};

export default AuditRecordsTable;
