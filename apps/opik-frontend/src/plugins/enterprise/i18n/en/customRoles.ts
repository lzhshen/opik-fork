import type zh from "../zh/customRoles";

const customRoles: Record<keyof typeof zh, string> = {
  create: "Create custom role",
  name: "Role name",
  namePlaceholder: "e.g. Evaluator",
  baseRole: "Base role",
  description: "Description",
  permission: "Permission",
  allow: "Allow",
  managementOnly: "Manage role only",
  added: "Added",
  removed: "Removed",
  cancel: "Cancel",
  save: "Save",
  saved: "Role saved",
  nameRequired: "Enter a role name",
  nameTaken: "A role with this name already exists",
  nameTooLong: "A role name is at most 64 characters",
  saveFailed: "The role could not be saved. Please try again later.",
  copySuffix: " copy",
  shadedLegend:
    "Shaded cells are where a custom role differs from its base role.",
};

export default customRoles;
