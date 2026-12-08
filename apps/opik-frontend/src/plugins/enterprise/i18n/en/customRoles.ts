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
  // Editing and deleting custom roles (US-ROLE-03, prototype modals `role` with an id and `delRole`).
  edit: "Edit custom role",
  inUse:
    "{n} member(s) use this role. Their permissions change as soon as you save.",
  deleteTitle: "Delete custom role",
  deleteConfirm: "Delete the role {name}?",
  delete: "Delete",
  deleted: "Role deleted",
  deleteInUse: "{n} member(s) use this role. Reassign them first",
  deleteFailed: "The role could not be deleted. Please try again later.",
  shadedLegend:
    "Shaded cells are where a custom role differs from its base role.",
};

export default customRoles;
