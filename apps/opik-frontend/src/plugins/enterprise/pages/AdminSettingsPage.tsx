import React, { useId } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import { Tag } from "@/ui/tag";
import { useToast } from "@/ui/use-toast";
import {
  IdentitySettings,
  changeAuditRetention,
  fetchAuditRetention,
  fetchIdentitySettings,
} from "../api";
import { useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";
import { AUDIT_QUERY_KEY } from "./AdminAuditPage";

const RETENTION_QUERY_KEY = ["enterprise", "audit-retention"];

type Messages = ReturnType<typeof useMessages>["adminSettings"];

/** A titled block of label / value rows, read-only (prototype `aSettings()` cards). */
const SettingsSection: React.FC<{
  title: string;
  children: React.ReactNode;
  note?: string;
}> = ({ title, children, note }) => {
  const headingId = useId();
  return (
    <section
      aria-labelledby={headingId}
      className="rounded-md border bg-background p-4"
    >
      <h2 id={headingId} className="comet-title-s">
        {title}
      </h2>
      <table className="mt-2">
        <tbody>{children}</tbody>
      </table>
      {note && <p className="comet-body-xs mt-2 text-muted-slate">{note}</p>}
    </section>
  );
};

const SettingsRow: React.FC<{ label: string; children: React.ReactNode }> = ({
  label,
  children,
}) => (
  <tr>
    <th
      scope="row"
      className="comet-body-s w-56 py-1.5 pr-4 text-left font-normal text-muted-slate"
    >
      {label}
    </th>
    <td className="comet-body-s flex flex-wrap items-center gap-2 py-1.5">
      {children}
    </td>
  </tr>
);

const ADAPTER_DESCRIPTIONS: Record<string, keyof Messages> = {
  oidc: "oidcDescription",
  stub: "stubDescription",
};

const IdentitySourceRows: React.FC<{
  settings: IdentitySettings;
  messages: Messages;
}> = ({ settings, messages }) => {
  const description = ADAPTER_DESCRIPTIONS[settings.activeAdapter];
  return (
    <>
      <SettingsRow label={messages.activeAdapter}>
        <Tag variant="purple">{settings.activeAdapter}</Tag>
        {description && <span>{messages[description]}</span>}
      </SettingsRow>
      <SettingsRow label={messages.availableAdapters}>
        {settings.availableAdapters.map(({ name, implemented }) => (
          <Tag key={name} variant={implemented ? "gray" : "yellow"}>
            {implemented
              ? name
              : messages.notImplementedAdapter.replace("{name}", name)}
          </Tag>
        ))}
      </SettingsRow>
      <SettingsRow label={messages.builtInAdmin}>
        <Tag variant={settings.builtInAdminEnabled ? "green" : "gray"}>
          {settings.builtInAdminEnabled ? messages.enabled : messages.disabled}
        </Tag>
      </SettingsRow>
    </>
  );
};

/**
 * The audit log's retention (prototype `aSettings()` / `sf`, US-AUD-03): one of four choices; a change is saved at
 * once, recorded by the service, and shown on the audit log.
 */
const AuditRetentionSection: React.FC<{ messages: Messages }> = ({
  messages,
}) => {
  const queryClient = useQueryClient();
  const { toast } = useToast();
  const { data, isPending } = useQuery({
    queryKey: RETENTION_QUERY_KEY,
    queryFn: fetchAuditRetention,
  });
  const change = useMutation({
    mutationFn: changeAuditRetention,
    onSuccess: (retention) => {
      queryClient.setQueryData(RETENTION_QUERY_KEY, retention);
      return queryClient.invalidateQueries({ queryKey: AUDIT_QUERY_KEY });
    },
    onError: () =>
      toast({
        description: messages.retentionChangeFailed,
        variant: "destructive",
      }),
  });
  return (
    <SettingsSection title={messages.auditLog}>
      {data ? (
        <SettingsRow label={messages.retention}>
          <select
            className="rounded border bg-background px-2 py-1.5"
            aria-label={messages.retention}
            value={data.retentionDays}
            disabled={change.isPending}
            onChange={(event) => change.mutate(Number(event.target.value))}
          >
            {data.options.map((days) => (
              <option key={days} value={days}>
                {messages.retentionDays.replace("{days}", String(days))}
              </option>
            ))}
          </select>
        </SettingsRow>
      ) : (
        !isPending && (
          <tr>
            <td role="alert" className="comet-body-s text-destructive">
              {messages.retentionUnavailable}
            </td>
          </tr>
        )
      )}
    </SettingsSection>
  );
};

/**
 * The admin console's settings (prototype `aSettings()`, US-SET-01): the interface language and the identity source as
 * deployed, read-only; and the audit log's retention (US-AUD-03), the one thing that can be changed. Member admission
 * and service accounts are fixed rules, not settings.
 */
const AdminSettingsPage: React.FC = () => {
  const { adminConsole, adminSettings: messages } = useMessages();
  const { data, isPending } = useQuery({
    queryKey: ["enterprise", "identity-settings"],
    queryFn: fetchIdentitySettings,
  });

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.settings}</h1>
      <AuditRetentionSection messages={messages} />
      <SettingsSection title={messages.interfaceLanguage}>
        <SettingsRow label={messages.defaultLanguage}>
          <Tag variant="purple">{messages.defaultLanguageValue}</Tag>
          <span>{messages.languageSwitchHint}</span>
        </SettingsRow>
      </SettingsSection>
      <SettingsSection
        title={messages.identitySource}
        note={messages.readOnlyNote}
      >
        {data ? (
          <IdentitySourceRows settings={data} messages={messages} />
        ) : (
          !isPending && (
            <tr>
              <td role="alert" className="comet-body-s text-destructive">
                {messages.settingsUnavailable}
              </td>
            </tr>
          )
        )}
      </SettingsSection>
    </AdminConsolePage>
  );
};

export default AdminSettingsPage;
