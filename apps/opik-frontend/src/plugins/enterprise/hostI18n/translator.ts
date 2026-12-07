import type { Locale } from "../i18n";
import glossary from "./glossary";

export type HostTranslator = {
  setLocale: (locale: Locale) => void;
  uninstall: () => void;
};

/** What a text node read before it was translated, and what it was set to. */
type Shown = { original: string; shown: string };

const lookup = (text: string): string | undefined => {
  const key = text.trim();
  if (!key || !Object.hasOwn(glossary, key)) return undefined;
  return text.replace(key, glossary[key]);
};

/**
 * Keeps the text under `root` in `locale`: in Chinese every piece of Opik's own text that is in the glossary is shown
 * in Chinese, including text rendered later; anything else is left as it is.
 */
export const installHostTranslator = (
  root: Node,
  initialLocale: Locale,
): HostTranslator => {
  let locale = initialLocale;
  const texts = new WeakMap<Text, Shown>();

  const translateText = (node: Text) => {
    const current = node.data;
    const known = texts.get(node);
    const original =
      known && known.shown === current ? known.original : current;
    const wanted = (locale === "zh" && lookup(original)) || original;
    if (wanted === original) texts.delete(node);
    else texts.set(node, { original, shown: wanted });
    if (wanted !== current) node.data = wanted;
  };

  const translateTree = (node: Node) => {
    if (node.nodeType === Node.TEXT_NODE) {
      translateText(node as Text);
      return;
    }
    const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
    for (let text = walker.nextNode(); text; text = walker.nextNode()) {
      translateText(text as Text);
    }
  };

  const observer = new MutationObserver((mutations) => {
    for (const mutation of mutations) {
      if (mutation.type === "characterData") {
        translateText(mutation.target as Text);
      } else {
        mutation.addedNodes.forEach(translateTree);
      }
    }
  });
  observer.observe(root, {
    subtree: true,
    childList: true,
    characterData: true,
  });
  translateTree(root);

  return {
    setLocale: (next) => {
      locale = next;
      translateTree(root);
    },
    uninstall: () => observer.disconnect(),
  };
};
