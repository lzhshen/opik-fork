import React, { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useSearch } from "@tanstack/react-router";
import dayjs from "dayjs";

import { useActiveWorkspaceName } from "@/store/AppStore";
import { Button } from "@/ui/button";
import { Input } from "@/ui/input";
import { Tag } from "@/ui/tag";
import {
  WorkspaceMember,
  fetchServiceAccounts,
  fetchWorkspaceAuditRecords,
  fetchWorkspaceMembers,
} from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import AddMembersDialog from "./AddMembersDialog";
import AuditRecordsTable from "./AuditRecordsTable";
import MemberRoleSelect from "./MemberRoleSelect";
import RemoveMemberDialog from "./RemoveMemberDialog";
import ServiceAccountsTab from "./ServiceAccountsTab";

type Tab = "members" | "serviceAccounts" | "audit";

const TABS: Tab[] = ["members", "serviceAccounts", "audit"];

const formatDate = (value: string | null) =>
  value ? dayjs(value).format("YYYY-MM-DD") : "—";

/** Case-insensitive match on account, name, department and the role, by its code and as shown (prototype `pMembers()`). */
const matches = (member: WorkspaceMember, roleLabel: string, query: string) =>
  [member.account, member.name, member.department, member.roleName, roleLabel]
    .join(" ")
    .toLowerCase()
    .includes(query);

/**
 * Access management (US-MEM-01, US-MEM-02, US-SA-01): who can reach this workspace's data and with which role, and the
 * service accounts applications use. Platform admins are not listed. Adding members opens a dialog; each row's role
 * can be changed in place and the member removed after confirming (US-MEM-03), except on the person's own row.
 * The activity log tab (US-AUD-04) lists this workspace's own records, without the workspace and source IP columns.
 * `?tab=serviceAccounts` or `?tab=audit` opens it on that tab (the overview's links, US-OVW-02, US-AUD-04); members
 * otherwise.
 */
const AccessManagementPage: React.FC = () => {
  const workspaceName = useActiveWorkspaceName();
  const principal = usePrincipal();
  const { locale } = useLocale();
  const {
    access,
    addMembers,
    memberChanges,
    serviceAccounts: serviceAccountMessages,
    workspaceAudit,
  } = useMessages();
  const [query, setQuery] = useState("");
  const { tab: requestedTab } = useSearch({ strict: false }) as {
    tab?: unknown;
  };
  const [tab, setTab] = useState<Tab>(
    TABS.includes(requestedTab as Tab) ? (requestedTab as Tab) : "members",
  );
  const [adding, setAdding] = useState(false);
  const [removing, setRemoving] = useState<WorkspaceMember | null>(null);
  const membersQueryKey = ["enterprise", "members", workspaceName] as const;

  const { data: members, isPending } = useQuery({
    queryKey: membersQueryKey,
    queryFn: () => fetchWorkspaceMembers(workspaceName),
    enabled: Boolean(workspaceName),
  });

  const serviceAccountsKey = ["enterprise", "service-accounts", workspaceName];
  const { data: serviceAccounts, isPending: serviceAccountsPending } = useQuery(
    {
      queryKey: serviceAccountsKey,
      queryFn: () => fetchServiceAccounts(workspaceName),
      enabled: Boolean(workspaceName),
    },
  );

  const { data: auditRecords } = useQuery({
    queryKey: ["enterprise", "workspace-audit", workspaceName],
    queryFn: () => fetchWorkspaceAuditRecords(workspaceName),
    enabled: tab === "audit" && Boolean(workspaceName),
  });

  const rows = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return (members ?? [])
      .map((member) => ({
        member,
        roleLabel: formatRoleLabel(member.roleName, locale),
      }))
      .filter(({ member, roleLabel }) => matches(member, roleLabel, needle));
  }, [members, query, locale]);

  return (
    <div className="pt-6">
      <h1 className="comet-title-l">{access.title}</h1>
      <p className="comet-body-s mt-1 text-muted-slate">{access.subtitle}</p>

      {!isPending && members === null ? (
        <p className="comet-body-s mt-6 text-muted-slate">{access.noAccess}</p>
      ) : (
        <>
          <div role="tablist" className="mt-4 flex gap-4 border-b">
            {(
              [
                [
                  "members",
                  access.membersTab.replace(
                    "{count}",
                    String(members?.length ?? 0),
                  ),
                ],
                [
                  "serviceAccounts",
                  serviceAccountMessages.tab.replace(
                    "{count}",
                    String(serviceAccounts?.length ?? 0),
                  ),
                ],
                ["audit", workspaceAudit.tab],
              ] as [Tab, string][]
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                role="tab"
                aria-selected={tab === id}
                onClick={() => setTab(id)}
                className={
                  tab === id
                    ? "comet-body-s-accented -mb-px border-b-2 border-primary pb-2 text-foreground"
                    : "comet-body-s -mb-px border-b-2 border-transparent pb-2 text-muted-slate"
                }
              >
                {label}
              </button>
            ))}
          </div>

          {tab === "audit" ? (
            <div role="tabpanel">
              <div
                role="note"
                className="comet-body-s my-4 rounded-md bg-muted px-4 py-3 text-muted-slate"
              >
                {workspaceAudit.callout}
              </div>
              {auditRecords && (
                <AuditRecordsTable records={auditRecords} full={false} />
              )}
            </div>
          ) : tab === "serviceAccounts" ? (
            <ServiceAccountsTab
              workspaceName={workspaceName}
              listQueryKey={serviceAccountsKey}
              serviceAccounts={serviceAccounts}
              isPending={serviceAccountsPending}
            />
          ) : (
            <>
              <div
                role="note"
                className="comet-body-s my-4 rounded-md bg-muted px-4 py-3 text-muted-slate"
              >
                {access.callout}
              </div>

              <div className="mb-3 flex items-center justify-between gap-2">
                <Input
                  className="w-72"
                  placeholder={access.searchPlaceholder}
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                />
                {members && (
                  <Button
                    type="button"
                    size="sm"
                    onClick={() => setAdding(true)}
                  >
                    {addMembers.open}
                  </Button>
                )}
              </div>

              <table className="comet-body-s w-full rounded-md border bg-background">
                <thead>
                  <tr className="border-b text-left text-muted-slate">
                    <th className="px-4 py-2 font-medium">
                      {access.columnName}
                    </th>
                    <th className="px-4 py-2 font-medium">
                      {access.columnDepartment}
                    </th>
                    <th className="px-4 py-2 font-medium">
                      {access.columnJoined}
                    </th>
                    <th className="px-4 py-2 font-medium">
                      {access.columnRole}
                    </th>
                    <th className="px-4 py-2" />
                  </tr>
                </thead>
                <tbody>
                  {rows.map(({ member }) => {
                    const self = member.account === principal?.account;
                    const name = member.name ?? member.account;
                    return (
                      <tr
                        key={member.account}
                        className="border-b last:border-0"
                      >
                        <td className="px-4 py-2">
                          <div className="flex items-center gap-2">
                            <span className="font-medium">
                              {member.name ?? member.account}
                            </span>
                            {member.account === principal?.account && (
                              <Tag variant="primary">{access.you}</Tag>
                            )}
                            {member.neverSignedIn && (
                              <Tag variant="yellow">{access.neverSignedIn}</Tag>
                            )}
                          </div>
                          <div className="comet-body-xs text-muted-slate">
                            {member.account}
                          </div>
                        </td>
                        <td className="px-4 py-2 text-muted-slate">
                          {member.department ?? "—"}
                        </td>
                        <td className="px-4 py-2 text-muted-slate">
                          {formatDate(member.joinedAt)}
                        </td>
                        <td className="px-4 py-2">
                          <MemberRoleSelect
                            workspaceName={workspaceName}
                            member={member}
                            self={self}
                            membersQueryKey={membersQueryKey}
                          />
                        </td>
                        <td className="px-4 py-2 text-right">
                          <Button
                            type="button"
                            variant="ghost"
                            size="sm"
                            aria-label={memberChanges.removeOf.replace(
                              "{name}",
                              name,
                            )}
                            title={
                              self
                                ? memberChanges.cannotRemoveYourself
                                : undefined
                            }
                            disabled={self}
                            onClick={() => setRemoving(member)}
                          >
                            {memberChanges.remove}
                          </Button>
                        </td>
                      </tr>
                    );
                  })}
                  {!isPending && rows.length === 0 && (
                    <tr>
                      <td
                        colSpan={5}
                        className="px-4 py-6 text-center text-muted-slate"
                      >
                        {access.noMembers}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
              <RemoveMemberDialog
                workspaceName={workspaceName}
                member={removing}
                onClose={() => setRemoving(null)}
                membersQueryKey={membersQueryKey}
              />
              {members && (
                <AddMembersDialog
                  open={adding}
                  onOpenChange={setAdding}
                  workspaceName={workspaceName}
                  members={members}
                  membersQueryKey={membersQueryKey}
                />
              )}
            </>
          )}
        </>
      )}
    </div>
  );
};

export default AccessManagementPage;
