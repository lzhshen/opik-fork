import { create } from "zustand";

import enAccess from "./en/access";
import enAccountDisabled from "./en/accountDisabled";
import enApiKeys from "./en/apiKeys";
import enCustomRoles from "./en/customRoles";
import enAddMembers from "./en/addMembers";
import enAdminAudit from "./en/adminAudit";
import enAdminConsole from "./en/adminConsole";
import enAdminOverview from "./en/adminOverview";
import enAdminRoles from "./en/adminRoles";
import enAdminServiceAccounts from "./en/adminServiceAccounts";
import enAdminSettings from "./en/adminSettings";
import enAdminUsers from "./en/adminUsers";
import enArchiveWorkspace from "./en/archiveWorkspace";
import enLanguage from "./en/language";
import enLogin from "./en/login";
import enMemberChanges from "./en/memberChanges";
import enNavigation from "./en/navigation";
import enNoWorkspace from "./en/noWorkspace";
import enOverview from "./en/overview";
import enPermissions from "./en/permissions";
import enPlatformAdmin from "./en/platformAdmin";
import enRoles from "./en/roles";
import enServiceAccounts from "./en/serviceAccounts";
import enUsage from "./en/usage";
import enUserMenu from "./en/userMenu";
import enWorkspaceAudit from "./en/workspaceAudit";
import enWorkspaceDetail from "./en/workspaceDetail";
import enWorkspaceSelector from "./en/workspaceSelector";
import enWorkspaces from "./en/workspaces";
import zhAccess from "./zh/access";
import zhAccountDisabled from "./zh/accountDisabled";
import zhApiKeys from "./zh/apiKeys";
import zhCustomRoles from "./zh/customRoles";
import zhAddMembers from "./zh/addMembers";
import zhAdminAudit from "./zh/adminAudit";
import zhAdminConsole from "./zh/adminConsole";
import zhAdminOverview from "./zh/adminOverview";
import zhAdminRoles from "./zh/adminRoles";
import zhAdminServiceAccounts from "./zh/adminServiceAccounts";
import zhAdminSettings from "./zh/adminSettings";
import zhAdminUsers from "./zh/adminUsers";
import zhArchiveWorkspace from "./zh/archiveWorkspace";
import zhLanguage from "./zh/language";
import zhLogin from "./zh/login";
import zhMemberChanges from "./zh/memberChanges";
import zhNavigation from "./zh/navigation";
import zhNoWorkspace from "./zh/noWorkspace";
import zhOverview from "./zh/overview";
import zhPermissions from "./zh/permissions";
import zhPlatformAdmin from "./zh/platformAdmin";
import zhRoles from "./zh/roles";
import zhServiceAccounts from "./zh/serviceAccounts";
import zhUsage from "./zh/usage";
import zhUserMenu from "./zh/userMenu";
import zhWorkspaceAudit from "./zh/workspaceAudit";
import zhWorkspaceDetail from "./zh/workspaceDetail";
import zhWorkspaceSelector from "./zh/workspaceSelector";
import zhWorkspaces from "./zh/workspaces";

const messages = {
  zh: {
    access: zhAccess,
    accountDisabled: zhAccountDisabled,
    addMembers: zhAddMembers,
    apiKeys: zhApiKeys,
    adminAudit: zhAdminAudit,
    adminConsole: zhAdminConsole,
    adminOverview: zhAdminOverview,
    adminRoles: zhAdminRoles,
    adminServiceAccounts: zhAdminServiceAccounts,
    adminSettings: zhAdminSettings,
    adminUsers: zhAdminUsers,
    archiveWorkspace: zhArchiveWorkspace,
    customRoles: zhCustomRoles,
    language: zhLanguage,
    login: zhLogin,
    memberChanges: zhMemberChanges,
    navigation: zhNavigation,
    noWorkspace: zhNoWorkspace,
    overview: zhOverview,
    permissions: zhPermissions,
    platformAdmin: zhPlatformAdmin,
    roles: zhRoles,
    serviceAccounts: zhServiceAccounts,
    usage: zhUsage,
    userMenu: zhUserMenu,
    workspaceAudit: zhWorkspaceAudit,
    workspaceDetail: zhWorkspaceDetail,
    workspaceSelector: zhWorkspaceSelector,
    workspaces: zhWorkspaces,
  },
  en: {
    access: enAccess,
    accountDisabled: enAccountDisabled,
    addMembers: enAddMembers,
    apiKeys: enApiKeys,
    adminAudit: enAdminAudit,
    adminConsole: enAdminConsole,
    adminOverview: enAdminOverview,
    adminRoles: enAdminRoles,
    adminServiceAccounts: enAdminServiceAccounts,
    adminSettings: enAdminSettings,
    adminUsers: enAdminUsers,
    archiveWorkspace: enArchiveWorkspace,
    customRoles: enCustomRoles,
    language: enLanguage,
    login: enLogin,
    memberChanges: enMemberChanges,
    navigation: enNavigation,
    noWorkspace: enNoWorkspace,
    overview: enOverview,
    permissions: enPermissions,
    platformAdmin: enPlatformAdmin,
    roles: enRoles,
    serviceAccounts: enServiceAccounts,
    usage: enUsage,
    userMenu: enUserMenu,
    workspaceAudit: enWorkspaceAudit,
    workspaceDetail: enWorkspaceDetail,
    workspaceSelector: enWorkspaceSelector,
    workspaces: enWorkspaces,
  },
};

export type Locale = keyof typeof messages;

// A personal browser preference (rule 8): it lives outside the session so that signing out keeps it.
const STORAGE_KEY = "opik.enterprise.locale";
const DEFAULT_LOCALE: Locale = "zh";

const isLocale = (value: unknown): value is Locale =>
  typeof value === "string" && Object.hasOwn(messages, value);

const readStoredLocale = (): Locale => {
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY);
    return isLocale(stored) ? stored : DEFAULT_LOCALE;
  } catch {
    return DEFAULT_LOCALE;
  }
};

const storeLocale = (locale: Locale) => {
  try {
    window.localStorage.setItem(STORAGE_KEY, locale);
  } catch {
    // Storage can be blocked (e.g. privacy mode); the choice then lasts until the page reloads.
  }
};

type LocaleState = {
  locale: Locale;
  toggleLocale: () => void;
};

const useLocaleStore = create<LocaleState>((set) => ({
  locale: readStoredLocale(),
  toggleLocale: () =>
    set(({ locale }) => {
      const next: Locale = locale === "zh" ? "en" : "zh";
      storeLocale(next);
      return { locale: next };
    }),
}));

export const useLocale = () => useLocaleStore();

export const useMessages = (locale?: Locale) => {
  const current = useLocaleStore((state) => state.locale);
  return messages[locale ?? current];
};

/** The words of one language, for code that is handed the language rather than reading it. */
export const messagesOf = (locale: Locale) => messages[locale];

/**
 * Display name of a workspace role (prototype `rl()`): built-in roles follow the language,
 * anything else is a custom role name typed by a platform admin and is shown as is (rule 8).
 */
export const formatRoleLabel = (
  role: string,
  locale: Locale = useLocaleStore.getState().locale,
): string => {
  const roles: Record<string, string> = messages[locale].roles;
  return Object.hasOwn(roles, role) ? roles[role] : role;
};
