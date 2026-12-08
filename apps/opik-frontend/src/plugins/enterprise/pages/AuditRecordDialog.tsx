import React from "react";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { AuditRecord, WorkspaceAuditRecord } from "../api";
import { useLocale, useMessages } from "../i18n";
import { formatDateTime } from "./AdminUsersPage";

const NOT_AVAILABLE = "—";

/** The actor as `姓名（账号）`; a service account, or a key nobody holds, has no account of its own to repeat. */
const actorOf = (record: AuditRecord | WorkspaceAuditRecord) =>
  record.actorAccount && record.actorAccount !== record.actor
    ? `${record.actor}（${record.actorAccount}）`
    : record.actor;

/**
 * One audit record's ten fields (prototype modal `audit`), opened from its row; a workspace's own record, which comes
 * without the source IP, shows the other nine.
 */
const AuditRecordDialog: React.FC<{
  record: AuditRecord | WorkspaceAuditRecord | null;
  onClose: () => void;
}> = ({ record, onClose }) => {
  const { adminAudit: messages } = useMessages();
  const { locale } = useLocale();
  const fields: [string, React.ReactNode][] = record
    ? [
        [messages.time, formatDateTime(record.occurredAt)],
        [messages.actor, actorOf(record)],
        [messages.category, messages[record.category]],
        [messages.action, record.action[locale]],
        [messages.target, record.target ?? NOT_AVAILABLE],
        [messages.workspace, record.workspaceName ?? NOT_AVAILABLE],
        [messages.details, record.detail ?? NOT_AVAILABLE],
        ...("sourceIp" in record
          ? ([
              [
                messages.sourceIp,
                <span key="ip" className="font-mono">
                  {record.sourceIp ?? NOT_AVAILABLE}
                </span>,
              ],
            ] as [string, React.ReactNode][])
          : []),
        [
          messages.result,
          record.result === "SUCCESS" ? messages.success : messages.failure,
        ],
        [
          messages.recordId,
          <span key="id" className="font-mono">
            {record.recordCode}
          </span>,
        ],
      ]
    : [];

  return (
    <Dialog open={record !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{messages.dialogTitle}</DialogTitle>
        </DialogHeader>
        <table className="comet-body-s w-full">
          <tbody>
            {fields.map(([label, value]) => (
              <tr key={label} className="border-b last:border-b-0">
                <th
                  scope="row"
                  className="w-28 py-2 pr-3 text-left align-top font-normal text-muted-slate"
                >
                  {label}
                </th>
                <td className="break-all py-2">{value}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <DialogFooter>
          <Button onClick={onClose}>{messages.done}</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default AuditRecordDialog;
