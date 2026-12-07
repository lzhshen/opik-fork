import { useEffect, useRef, useState } from "react";

import { useLocale } from "../i18n";
import { HostTranslator, installHostTranslator } from "./translator";

/**
 * Shows Opik's own pages in the person's language (EN-06): while mounted, the words of the page (Radix pop-ups
 * included, as they render outside the app root) follow `useLocale()`.
 */
const HostPageTranslator = () => {
  const { locale } = useLocale();
  // Installed once with the language of the moment; later changes are handed to the installed translator.
  const [installLocale] = useState(locale);
  const translator = useRef<HostTranslator | null>(null);

  useEffect(() => {
    const installed = installHostTranslator(document.body, installLocale);
    translator.current = installed;
    return () => {
      installed.uninstall();
      translator.current = null;
    };
  }, [installLocale]);

  useEffect(() => {
    translator.current?.setLocale(locale);
  }, [locale]);

  return null;
};

export default HostPageTranslator;
