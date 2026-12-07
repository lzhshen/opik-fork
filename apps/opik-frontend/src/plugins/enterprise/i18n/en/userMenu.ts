import type zh from "../zh/userMenu";

const userMenu: Record<keyof typeof zh, string> = {
  open: "Open user menu",
  language: "Language",
  product: "Opik",
  platformAdmin: "Platform Admin",
  member: "Member",
  signOut: "Log out",
};

export default userMenu;
