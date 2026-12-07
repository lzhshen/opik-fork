import React from "react";

import { Button } from "@/ui/button";
import { Locale, useMessages } from "../i18n";

/**
 * EN-01 login page shell: proves the plugin can own a page outside any workspace (ADR-0003).
 * The real sign-in flow arrives with US-AUTH-01 / EN-02, so the button stays disabled.
 */
type LoginPageProps = {
  locale?: Locale;
};

const LoginPage: React.FC<LoginPageProps> = ({ locale }) => {
  const { language, login } = useMessages(locale);

  return (
    <main className="flex min-h-screen items-center justify-center bg-soft-background p-6">
      <section className="flex w-full max-w-sm flex-col gap-4 rounded-md border bg-background p-8 text-center">
        <div className="flex justify-end">
          <Button variant="link" size="sm" className="h-auto p-0">
            {language.switchTo}
          </Button>
        </div>
        <h1 className="comet-title-m">{login.title}</h1>
        <p className="comet-body-s text-muted-slate">{login.subtitle}</p>
        <Button disabled className="w-full">
          {login.signInWithCompanyAccount}
        </Button>
        <p className="comet-body-xs text-light-slate">{login.comingSoon}</p>
      </section>
    </main>
  );
};

export default LoginPage;
