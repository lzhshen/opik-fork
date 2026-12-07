import type zh from "../zh/serviceAccounts";

const serviceAccounts: Record<keyof typeof zh, string> = {
  tab: "Service accounts ({count})",
  intro:
    "A service account is the identity an application or pipeline uses to call Opik, for example an application reporting traces, a service reading prompts, a pipeline writing evaluation results, or a system sending feedback scores. Request separate accounts for development and production. Its keys work only in this workspace, its role decides what it can do, and it is not tied to any employee.",
  approvalNotice:
    "New service accounts need approval from a platform admin before keys can be created.",
  request: "Request service account",
  create: "Create service account",
  columnName: "Name",
  columnRole: "Role",
  columnPurpose: "Purpose",
  columnKeys: "Key",
  columnLastUsed: "Last used",
  columnStatus: "Status",
  columnRequestedBy: "Requested by",
  empty: "No service accounts yet",
  pending: "Pending approval",
  active: "Active",
  withdraw: "Withdraw",
  manageKeys: "Keys",
  delete: "Delete",
  deleteTitle: "Delete service account",
  deleteBody: "Delete {name}? Its {count} key(s) stop working immediately.",
  deleteConfirm: "Delete",
  deletedToast: "Service account deleted",
  dialogTitle: "Request service account",
  name: "Name",
  namePlaceholder: "e.g. support-agent-prod",
  workspace: "Workspace",
  role: "Role",
  purpose: "Purpose",
  purposePlaceholder: "e.g. the support bot reads prompts at runtime",
  roleHelp:
    "Read: the application only reads from Opik, e.g. fetching prompts. Write: it also writes, e.g. traces, evaluation results or feedback scores.",
  reviewNotice:
    "A platform admin reviews the request. After approval you can create keys here.",
  cancel: "Cancel",
  submit: "Submit request",
  createSubmit: "Create",
  nameRequired: "Enter a name",
  purposeRequired: "Enter a purpose",
  nameTaken: "A service account with this name already exists",
  roleNotAllowed: "A service account can only be Read or Write",
  submittedToast: "Request submitted for approval",
  withdrawnToast: "Request withdrawn",
  failed: "Something went wrong. Try again later.",
  noAccess:
    "You do not have permission to manage this workspace's service accounts.",
};

export default serviceAccounts;
