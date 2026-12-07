import type zh from "../zh/serviceAccounts";

const serviceAccounts: Record<keyof typeof zh, string> = {
  tab: "Service accounts ({count})",
  intro:
    "A service account is the identity an application or pipeline uses to call Opik, for example an application reporting traces, a service reading prompts, a pipeline writing evaluation results, or a system sending feedback scores. Request separate accounts for development and production. Its keys work only in this workspace, its role decides what it can do, and it is not tied to any employee.",
  approvalNotice:
    "New service accounts need approval from a platform admin before keys can be created.",
  request: "Request service account",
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
  noAccess:
    "You do not have permission to manage this workspace's service accounts.",
};

export default serviceAccounts;
