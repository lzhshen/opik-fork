import React, { useId } from "react";
import { useQuery } from "@tanstack/react-query";

import { Tag } from "@/ui/tag";
import { IdentitySettings, fetchIdentitySettings } from "../api";
import { useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";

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
 * The admin console's settings (prototype `aSettings()`, US-SET-01): the interface language and the identity source as
 * deployed. Nothing here can be edited; member admission and service accounts are fixed rules, not settings.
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
