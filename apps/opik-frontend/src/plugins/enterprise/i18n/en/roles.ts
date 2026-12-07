import type zh from "../zh/roles";

const roles: Record<keyof typeof zh, string> = {
  Manage: "Manage",
  Write: "Write",
  Annotate: "Annotate",
  Read: "Read",
};

export default roles;
