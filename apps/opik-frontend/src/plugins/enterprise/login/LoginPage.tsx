import React, { useEffect, useState } from "react";

import { Button } from "@/ui/button";
import { Input } from "@/ui/input";
import { Label } from "@/ui/label";
import {
  LocalLoginOutcome,
  SIGN_IN_ENTRY,
  fetchSignInOptions,
  signInAsBuiltInAdmin,
} from "../api";
import { Locale, useLocale, useMessages } from "../i18n";

type LoginPageProps = {
  locale?: Locale;
  /** Where to go once the built-in admin is signed in; the page after login belongs to US-AUTH-02. */
  onSignedIn?: () => void;
};

const goHome = () => window.location.assign("/");

/** In stub mode `?account=li.na` on the login page picks which sample person signs in (dev only). */
const accountHintFromUrl = () =>
  new URLSearchParams(window.location.search).get("account") ?? "";

/** The failure the sign-in callback sent the browser back with (`/login?signInError=...`), if any. */
const signInErrorFromUrl = () =>
  new URLSearchParams(window.location.search).get("signInError");

const signInErrorNotice = (
  code: string,
  login: ReturnType<typeof useMessages>["login"],
) => {
  switch (code) {
    case "rejected":
      return login.signInRejected;
    case "timed_out":
      return login.signInTimedOut;
    default:
      return login.signInFailed;
  }
};

/**
 * Where to come back to after signing in (US-AUTH-01 AC-6): the address the person opened, or the `returnTo` the
 * `/login` route was given. The management service accepts only paths on this site, never the login page.
 */
const returnToFromUrl = () => {
  const { pathname, search, hash } = window.location;
  if (pathname === "/login") {
    return new URLSearchParams(search).get("returnTo") ?? "";
  }
  const here = `${pathname}${search}${hash}`;
  return here === "/" ? "" : here;
};

/**
 * Login page (prototype `vLogin()`): company sign-in through the identity source, plus the built-in admin
 * sign-in when the deployment enables it (EN-02 AC-3 / AC-4) and the personal language switch (rule 8).
 */
const LoginPage: React.FC<LoginPageProps> = ({
  locale,
  onSignedIn = goHome,
}) => {
  const { language, login } = useMessages(locale);
  const { toggleLocale } = useLocale();
  const [builtInAdminEnabled, setBuiltInAdminEnabled] = useState(false);
  const accountHint = accountHintFromUrl();
  const returnTo = returnToFromUrl();
  const signInError = signInErrorFromUrl();

  useEffect(() => {
    let active = true;
    fetchSignInOptions()
      .then(
        (options) =>
          active && setBuiltInAdminEnabled(options.builtInAdminEnabled),
      )
      .catch(() => active && setBuiltInAdminEnabled(false));
    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="flex min-h-screen items-center justify-center bg-soft-background p-6">
      <section className="flex w-full max-w-sm flex-col gap-4 rounded-md border bg-background p-8">
        <div className="flex justify-end">
          <Button
            variant="link"
            size="sm"
            className="h-auto p-0"
            onClick={toggleLocale}
          >
            {language.switchTo}
          </Button>
        </div>
        <h1 className="comet-title-m text-center">{login.title}</h1>
        <p className="comet-body-s text-center text-muted-slate">
          {login.subtitle}
        </p>
        {signInError && (
          <p
            role="alert"
            className="comet-body-s rounded-md bg-destructive/10 p-3 text-center text-destructive"
          >
            {signInErrorNotice(signInError, login)}
          </p>
        )}
        <form
          method="get"
          action={SIGN_IN_ENTRY}
          className="flex flex-col gap-2"
        >
          {accountHint && (
            <input type="hidden" name="account" value={accountHint} />
          )}
          {returnTo && <input type="hidden" name="returnTo" value={returnTo} />}
          <Button type="submit" className="w-full">
            {login.signInWithCompanyAccount}
          </Button>
          <p className="comet-body-xs text-center text-light-slate">
            {login.redirectHint}
          </p>
        </form>
        {builtInAdminEnabled && (
          <BuiltInAdminSignIn locale={locale} onSignedIn={onSignedIn} />
        )}
      </section>
    </main>
  );
};

const BuiltInAdminSignIn: React.FC<{
  locale?: Locale;
  onSignedIn: () => void;
}> = ({ locale, onSignedIn }) => {
  const { login } = useMessages(locale);
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [outcome, setOutcome] = useState<LocalLoginOutcome | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setSubmitting(true);
    const result = await signInAsBuiltInAdmin(username, password).catch(
      (): LocalLoginOutcome => "unavailable",
    );
    setSubmitting(false);
    setOutcome(result);
    if (result === "signed-in") onSignedIn();
  };

  return (
    <details className="border-t pt-3">
      <summary className="comet-body-xs cursor-pointer text-muted-slate">
        {login.builtInAdminSignIn}
      </summary>
      <form onSubmit={submit} className="mt-3 flex flex-col gap-3">
        <div className="flex flex-col gap-1">
          <Label htmlFor="enterprise-admin-username">{login.username}</Label>
          <Input
            id="enterprise-admin-username"
            autoComplete="username"
            value={username}
            onChange={(event) => setUsername(event.target.value)}
          />
        </div>
        <div className="flex flex-col gap-1">
          <Label htmlFor="enterprise-admin-password">{login.password}</Label>
          <Input
            id="enterprise-admin-password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
        </div>
        {outcome === "bad-credentials" && (
          <p role="alert" className="comet-body-xs text-destructive">
            {login.badCredentials}
          </p>
        )}
        {outcome === "unavailable" && (
          <p role="alert" className="comet-body-xs text-destructive">
            {login.signInUnavailable}
          </p>
        )}
        <Button type="submit" variant="outline" disabled={submitting}>
          {login.signIn}
        </Button>
      </form>
    </details>
  );
};

export default LoginPage;
