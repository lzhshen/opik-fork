import React, { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";

import { Button } from "@/ui/button";
import { Tag, TagProps } from "@/ui/tag";
import {
  fetchDailySpans,
  fetchServiceAccountSummary,
  fetchUserSummary,
  fetchWorkspaceSummary,
} from "../api";
import { useMessages } from "../i18n";
import { ADMIN_SERVICE_ACCOUNTS_PATH, ADMIN_WORKSPACES_PATH } from "../landing";
import AdminConsolePage from "./AdminConsolePage";
import SpansTrend, { TrendRange } from "./SpansTrend";
import WorkspaceUsageTable from "./WorkspaceUsageTable";

type ToDo = {
  key: string;
  tag: string;
  tagVariant: TagProps["variant"];
  text: string;
  path: string;
};

type NumberCardProps = {
  label: string;
  value: React.ReactNode;
  /** The line under the number, when there is something to add. */
  note?: string;
};

const NumberCard: React.FC<NumberCardProps> = ({ label, value, note }) => (
  <section
    aria-label={label}
    className="min-w-40 grow rounded border px-4 py-3"
  >
    <div className="comet-body-xs text-muted-slate">{label}</div>
    <div className="comet-title-l">{value ?? "—"}</div>
    {note && <div className="comet-body-xs text-muted-slate">{note}</div>}
  </section>
);

const count = (template: string, n: number) =>
  template.replace("{count}", String(n));

/** "+8%" or "-3%" put into the template; nothing when there is no day before to compare with. */
const changeNote = (template: string, percent: number | null | undefined) =>
  percent === null || percent === undefined
    ? ""
    : template.replace("{change}", `${percent >= 0 ? "+" : ""}${percent}%`);

/** The admin console's overview (prototype `aOverview()`, US-ADM-01): where a platform admin lands. */
const AdminOverviewPage: React.FC = () => {
  const {
    adminConsole,
    adminOverview: messages,
    usage: usageMessages,
  } = useMessages();
  const navigate = useNavigate();
  const { data: workspaces, isPending: workspacesPending } = useQuery({
    queryKey: ["enterprise", "admin-overview", "workspaces"],
    queryFn: fetchWorkspaceSummary,
  });
  const { data: serviceAccounts, isPending: serviceAccountsPending } = useQuery(
    {
      queryKey: ["enterprise", "admin-overview", "service-accounts"],
      queryFn: fetchServiceAccountSummary,
    },
  );

  const { data: users } = useQuery({
    queryKey: ["enterprise", "admin-overview", "users"],
    queryFn: fetchUserSummary,
  });

  const [days, setDays] = useState<TrendRange>(30);
  const { data: dailySpans } = useQuery({
    queryKey: ["enterprise", "admin-overview", "daily-spans", days],
    queryFn: () => fetchDailySpans(days),
    placeholderData: keepPreviousData,
  });

  const pending = serviceAccounts?.pendingApprovalCount ?? 0;
  const withoutManager = workspaces?.workspacesWithoutManager ?? [];
  const toDos: ToDo[] = [];
  if (pending > 0) {
    toDos.push({
      key: "pending",
      tag: messages.pendingTag,
      tagVariant: "yellow",
      text: count(messages.pendingRequests, pending),
      path: ADMIN_SERVICE_ACCOUNTS_PATH,
    });
  }
  if (withoutManager.length > 0) {
    toDos.push({
      key: "without-manager",
      tag: messages.attentionTag,
      tagVariant: "red",
      text: count(
        messages.workspacesWithoutManager,
        withoutManager.length,
      ).replace("{names}", withoutManager.join(messages.nameSeparator)),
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
        {toDos.length === 0 &&
          !workspacesPending &&
          !serviceAccountsPending && (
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
      <div className="flex flex-wrap gap-3">
        <NumberCard
          label={messages.workspacesCard}
          value={workspaces?.activeCount}
          note={
            workspaces && workspaces.archivedCount > 0
              ? count(messages.archivedWorkspaces, workspaces.archivedCount)
              : ""
          }
        />
        <NumberCard
          label={messages.usersCard}
          value={users?.totalCount}
          note={
            users ? count(messages.activeUsers, users.activeLast7DaysCount) : ""
          }
        />
        <NumberCard
          label={messages.serviceAccountsCard}
          value={serviceAccounts?.activeCount}
          note={
            pending > 0 ? count(messages.pendingServiceAccounts, pending) : ""
          }
        />
        <NumberCard
          label={usageMessages.yesterdayCard}
          value={
            dailySpans === undefined
              ? undefined
              : (dailySpans?.yesterday?.spans.toLocaleString("en-US") ??
                usageMessages.noData)
          }
          note={changeNote(
            usageMessages.changeVsDayBefore,
            dailySpans?.yesterday?.changePercent,
          )}
        />
      </div>
      <SpansTrend days={days} onDaysChange={setDays} data={dailySpans} />
      <WorkspaceUsageTable />
    </AdminConsolePage>
  );
};

export default AdminOverviewPage;
