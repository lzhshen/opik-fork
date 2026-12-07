// The management service, reached on the same origin under /enterprise-api/ (ADR-0001).

export type PlatformRole = "PLATFORM_ADMIN" | "MEMBER";

export type Principal = {
  account: string;
  name: string;
  department: string;
  platformRole: PlatformRole;
};

export type SignInOptions = {
  builtInAdminEnabled: boolean;
};

export const SIGN_IN_ENTRY = "/enterprise-api/auth/sign-in";

const send = (path: string, init?: RequestInit) =>
  fetch(path, { credentials: "same-origin", ...init });

/** Who is signed in, or null without a live session. */
export const fetchCurrentPrincipal = async (): Promise<Principal | null> => {
  const response = await send("/enterprise-api/auth/me");
  return response.ok ? ((await response.json()) as Principal) : null;
};

export const fetchSignInOptions = async (): Promise<SignInOptions> => {
  const response = await send("/enterprise-api/auth/sign-in-options");
  if (!response.ok) return { builtInAdminEnabled: false };
  return (await response.json()) as SignInOptions;
};

export type LocalLoginOutcome = "signed-in" | "bad-credentials" | "unavailable";

export const signInAsBuiltInAdmin = async (
  username: string,
  password: string,
): Promise<LocalLoginOutcome> => {
  const response = await send("/enterprise-api/auth/local-login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  if (response.ok) return "signed-in";
  return response.status === 401 ? "bad-credentials" : "unavailable";
};

/** Ends the session server-side; a session that already ended answers 401, which leaves the person signed out too. */
export const signOut = async (): Promise<void> => {
  await send("/enterprise-api/auth/sign-out", { method: "POST" });
};
