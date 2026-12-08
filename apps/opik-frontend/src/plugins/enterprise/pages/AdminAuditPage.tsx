import React, { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import { Input } from "@/ui/input";
import { useToast } from "@/ui/use-toast";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import {
  AuditCategory,
  AuditRecord,
  AuditResult,
  AuditSearch,
  AuditTimeRange,
  exportAuditRecords,
  fetchAuditRecords,
  fetchWorkspaces,
  saveFile,
} from "../api";
import { useLocale, useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";
import AuditRecordDialog from "./AuditRecordDialog";
import { formatDateTime } from "./AdminUsersPage";

export const AUDIT_QUERY_KEY = ["enterprise", "admin-audit"];

const NOT_AVAILABLE = "—";

const EVERYTHING_LAST_30_DAYS: AuditSearch = {
  category: "",
  workspace: "",
  result: "",
  keyword: "",
  range: "30d",
};

const CATEGORIES: AuditCategory[] = [
  "AUTH",
  "MEMBER",
  "SERVICE_ACCOUNT",
  "WORKSPACE",
  "SETTINGS",
  "DATA",
];

/** A native select of the filter bar (prototype `sel()`): the first option, with an empty value, means any. */
const Filter: React.FC<{
  label: string;
  value: string;
  options: [value: string, label: string][];
  onChange: (value: string) => void;
}> = ({ label, value, options, onChange }) => (
  <select
    className="rounded border bg-background px-2 py-1.5"
    aria-label={label}
    value={value}
    onChange={(event) => onChange(event.target.value)}
  >
    {options.map(([optionValue, optionLabel]) => (
      <option key={optionValue} value={optionValue}>
        {optionLabel}
      </option>
    ))}
  </select>
);

/** 导出 CSV (prototype `aAudit()`, US-AUD-03): downloads the records of the current filters. */
const ExportButton: React.FC<{ search: AuditSearch }> = ({ search }) => {
  const { adminAudit: messages } = useMessages();
  const { locale } = useLocale();
  const { toast } = useToast();
  const [exporting, setExporting] = useState(false);
  const exportRecords = async () => {
    setExporting(true);
    try {
      const file = await exportAuditRecords(search, locale);
      if (file) {
        saveFile(file);
        toast({ description: messages.exported });
      } else {
        toast({ description: messages.exportFailed, variant: "destructive" });
      }
    } finally {
      setExporting(false);
    }
  };
  return (
    <Button
      variant="outline"
      className="ml-auto"
      disabled={exporting}
      onClick={exportRecords}
    >
      {messages.export}
    </Button>
  );
};

const AuditRow: React.FC<{ record: AuditRecord; onOpen: () => void }> = ({
  record,
  onOpen,
}) => {
  const { adminAudit: messages } = useMessages();
  const { locale } = useLocale();
  return (
    <TableRow
      className="cursor-pointer"
      tabIndex={0}
      onClick={onOpen}
      onKeyDown={(event) => {
        if (event.key === "Enter") onOpen();
      }}
    >
      <TableCell className="whitespace-nowrap text-muted-slate">
        {formatDateTime(record.occurredAt)}
      </TableCell>
      <TableCell className="whitespace-nowrap">{record.actor}</TableCell>
      <TableCell>
        <span className="comet-body-xs rounded bg-muted px-1.5 py-0.5">
          {messages[record.category]}
        </span>
      </TableCell>
      <TableCell>{record.action[locale]}</TableCell>
      <TableCell>{record.target ?? NOT_AVAILABLE}</TableCell>
      <TableCell>{record.workspaceName ?? NOT_AVAILABLE}</TableCell>
      <TableCell className="font-mono text-muted-slate">
        {record.sourceIp ?? NOT_AVAILABLE}
      </TableCell>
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
  );
};

/**
 * The admin console's audit log (prototype `aAudit()` / `auditTable()`, US-AUD-02): every record of the platform,
 * newest first, read-only; a row opens its details, and 导出 CSV downloads what the filters show (US-AUD-03). Platform admins only: anyone else opening it is sent back by the WorkspacePreloader before
 * it is rendered, and the service refuses them the records as well.
 */
const AdminAuditPage: React.FC = () => {
  const { adminConsole, adminAudit: messages } = useMessages();
  const [search, setSearch] = useState<AuditSearch>(EVERYTHING_LAST_30_DAYS);
  const narrow = (change: Partial<AuditSearch>) =>
    setSearch((current) => ({ ...current, ...change }));
  const query = { ...search, keyword: search.keyword.trim() };
  const { data: log, isPending } = useQuery({
    queryKey: [...AUDIT_QUERY_KEY, query],
    queryFn: () => fetchAuditRecords(query),
    placeholderData: keepPreviousData,
  });
  const { data: workspaces } = useQuery({
    queryKey: [...AUDIT_QUERY_KEY, "workspaces"],
    queryFn: fetchWorkspaces,
  });
  const records = log?.records ?? [];
  const [opened, setOpened] = useState<AuditRecord | null>(null);

  return (
    <AdminConsolePage>
      <div className="flex items-center">
        <h1 className="comet-title-l">{adminConsole.audit}</h1>
        <ExportButton search={query} />
      </div>
      {log && (
        <p className="comet-body-s rounded border bg-muted px-4 py-3 text-muted-slate">
          {messages.intro.replace("{days}", String(log.retentionDays))}
        </p>
      )}
      <div className="flex flex-wrap items-center gap-2">
        <Input
          className="w-60"
          value={search.keyword}
          placeholder={messages.search}
          onChange={(event) => narrow({ keyword: event.target.value })}
        />
        <Filter
          label={messages.categoryFilter}
          value={search.category}
          options={[
            ["", messages.allCategories],
            ...CATEGORIES.map((category): [string, string] => [
              category,
              messages[category],
            ]),
          ]}
          onChange={(category) =>
            narrow({ category: category as AuditCategory | "" })
          }
        />
        <Filter
          label={messages.workspaceFilter}
          value={search.workspace}
          options={[
            ["", messages.allWorkspaces],
            ...(workspaces ?? []).map(({ name }): [string, string] => [
              name,
              name,
            ]),
          ]}
          onChange={(workspace) => narrow({ workspace })}
        />
        <Filter
          label={messages.resultFilter}
          value={search.result}
          options={[
            ["", messages.allResults],
            ["SUCCESS", messages.success],
            ["FAILURE", messages.failure],
          ]}
          onChange={(result) => narrow({ result: result as AuditResult | "" })}
        />
        <Filter
          label={messages.rangeFilter}
          value={search.range}
          options={[
            ["30d", messages.last30Days],
            ["7d", messages.last7Days],
            ["today", messages.today],
          ]}
          onChange={(range) => narrow({ range: range as AuditTimeRange })}
        />
        {log && (
          <span className="comet-body-xs ml-auto text-muted-slate">
            {messages.count.replace("{n}", String(records.length))}
          </span>
        )}
      </div>
      {log === null && (
        <p role="alert" className="comet-body-s text-destructive">
          {messages.unavailable}
        </p>
      )}
      {!isPending && log && (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{messages.time}</TableHead>
              <TableHead>{messages.actor}</TableHead>
              <TableHead>{messages.category}</TableHead>
              <TableHead>{messages.action}</TableHead>
              <TableHead>{messages.target}</TableHead>
              <TableHead>{messages.workspace}</TableHead>
              <TableHead>{messages.sourceIp}</TableHead>
              <TableHead>{messages.result}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {records.length === 0 ? (
              <TableRow>
                <TableCell
                  colSpan={8}
                  className="py-6 text-center text-muted-slate"
                >
                  {messages.noRecords}
                </TableCell>
              </TableRow>
            ) : (
              records.map((record) => (
                <AuditRow
                  key={record.recordCode}
                  record={record}
                  onOpen={() => setOpened(record)}
                />
              ))
            )}
          </TableBody>
        </Table>
      )}
      <AuditRecordDialog record={opened} onClose={() => setOpened(null)} />
    </AdminConsolePage>
  );
};

export default AdminAuditPage;
