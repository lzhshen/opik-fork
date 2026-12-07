import type zh from "../zh/userMenu";

const userMenu: Record<keyof typeof zh, string> = {
  platformAdmin: "Platform Admin",
  member: "Member",
};

export default userMenu;
