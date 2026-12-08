import type zh from "../zh/adminSettings";

const adminSettings: Record<keyof typeof zh, string> = {
  auditLog: "Audit log",
  retention: "Retention",
  retentionDays: "{days} days",
  retentionUnavailable:
    "The audit log retention can't be read right now. Please try again later.",
  retentionChangeFailed:
    "The retention could not be changed. Please try again later.",
  interfaceLanguage: "Interface language",
  defaultLanguage: "Default language",
  defaultLanguageValue: "中文",
  languageSwitchHint: "Users can switch to English from the avatar menu",
  identitySource: "Identity source",
  activeAdapter: "Active adapter",
  oidcDescription: "standard OpenID Connect (dev / test)",
  stubDescription: "test double (local development and automated tests only)",
  availableAdapters: "Available adapters",
  notImplementedAdapter: "{name} — to be built for production",
  builtInAdmin: "Built-in administrator account",
  enabled: "Enabled",
  disabled: "Disabled",
  readOnlyNote: "Configured at deployment time, shown here read-only.",
  settingsUnavailable:
    "The identity source settings can't be read right now. Please try again later.",
};

export default adminSettings;
