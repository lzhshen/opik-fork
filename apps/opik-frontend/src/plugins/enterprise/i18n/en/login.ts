import type zh from "../zh/login";

const login: Record<keyof typeof zh, string> = {
  title: "Sign in to your company's Opik",
  subtitle: "Sign in with your company account to open your workspaces",
  signInWithCompanyAccount: "Sign in with company account",
  redirectHint: "You will be redirected to the company sign-in page",
  builtInAdminSignIn: "Built-in administrator sign-in",
  username: "Username",
  password: "Password",
  signIn: "Sign in",
  badCredentials: "Incorrect username or password",
  signInUnavailable: "Sign-in is unavailable right now, please try again later",
  signInRejected: "Sign-in was rejected by the identity provider",
  signInTimedOut: "Sign-in timed out, please try again",
  signInFailed: "Sign-in failed, please try again",
};

export default login;
