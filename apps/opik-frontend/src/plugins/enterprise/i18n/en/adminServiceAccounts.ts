import type zh from "../zh/adminServiceAccounts";

const adminServiceAccounts: Record<keyof typeof zh, string> = {
  intro:
    "All service accounts across workspaces, pending items first. Create new ones from a workspace: Access management → Service accounts.",
  columnWorkspace: "Workspace",
  review: "Review",
  listUnavailable:
    "The service account list cannot be loaded right now. Try again later.",
  dialogTitle: "Review service account request",
  serviceAccount: "Service account",
  workspace: "Workspace",
  requestedBy: "Requested by",
  role: "Role",
  purpose: "Purpose",
  reviewHint:
    "When reviewing, check that the purpose is clear and the role matches it (grant Read when Read is enough).",
  comment: "Comment (optional)",
  reject: "Reject",
  approve: "Approve",
  approvedToast: "Approved {name}. The requester can now create keys",
  rejectedToast: "Rejected",
  goneToast: "This request no longer exists",
};

export default adminServiceAccounts;
