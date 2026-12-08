import React from "react";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { AuditRecord } from "../api";
import { useLocale, useMessages } from "../i18n";
import { formatDateTime } from "./AdminUsersPage";

const NOT_AVAILABLE = "—";

/** The actor as `姓名（账号）`; a service account, or a key nobody holds, has no account of its own to repeat. */
const actorOf = (record: AuditRecord) =>
  record.actorAccount && record.actorAccount !== record.actor
    ? `${record.actor}（${record.actorAccount}）`
    : record.actor;

/** One audit record's ten fields (prototype modal `audit`), opened from its row in the audit log. */
const AuditRecordDialog: React.FC<{
  record: AuditRecord | null;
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
        [
          messages.sourceIp,
          <span key="ip" className="font-mono">
            {record.sourceIp ?? NOT_AVAILABLE}
          </span>,
        ],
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
