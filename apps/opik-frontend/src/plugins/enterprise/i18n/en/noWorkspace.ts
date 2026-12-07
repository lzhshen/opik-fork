import type zh from "../zh/noWorkspace";

const noWorkspace: Record<keyof typeof zh, string> = {
  title: "You don't have a workspace yet",
  hint: "Ask a workspace manager to add you to their workspace. They can find you by name or username.",
  signedInAs: "Signed in as",
};

export default noWorkspace;
