import type { Locale } from "../i18n";
import glossary from "./glossary";

export type HostTranslator = {
  setLocale: (locale: Locale) => void;
  uninstall: () => void;
};

/** What a piece of text read before it was translated, and what it was set to. */
type Shown = { original: string; shown: string };

const TRANSLATED_ATTRIBUTE = "placeholder";

/**
 * Where Opik shows people's data rather than its own words (rule 8: what people enter is never translated): table
 * data cells (project names, trace inputs and outputs…), text being edited, and code.
 */
const USER_DATA =
  'tbody td, textarea, [contenteditable]:not([contenteditable="false"]), code, pre, script, style';

const isUserData = (node: Node): boolean => {
  const element =
    node.nodeType === Node.ELEMENT_NODE
      ? (node as Element)
      : node.parentElement;
  return Boolean(element?.closest(USER_DATA));
};

const lookup = (text: string): string | undefined => {
  const key = text.trim();
  if (!key || !Object.hasOwn(glossary, key)) return undefined;
  return text.replace(key, glossary[key]);
};

/**
 * Keeps the words under `root` in `locale`: in Chinese every piece of Opik's own text (text and search-box
 * placeholders) that is in the glossary is shown in Chinese, including what is rendered or changed later; anything
 * else is left as it is. Back in English, every translated piece reads its original again.
 */
export const installHostTranslator = (
  root: Node,
  initialLocale: Locale,
): HostTranslator => {
  let locale = initialLocale;
  const texts = new WeakMap<Text, Shown>();
  const placeholders = new WeakMap<Element, Shown>();

  /** The text to show now, given what is shown and what was shown before; records it for the way back. */
  const follow = <K extends Node>(
    shownBy: WeakMap<K, Shown>,
    owner: K,
    current: string,
  ): string => {
    const known = shownBy.get(owner);
    const original =
      known && known.shown === current ? known.original : current;
    const translated =
      locale === "zh" && !isUserData(owner) ? lookup(original) : undefined;
    const wanted = translated ?? original;
    if (wanted === original) shownBy.delete(owner);
    else shownBy.set(owner, { original, shown: wanted });
    return wanted;
  };

  const translateText = (node: Text) => {
    const wanted = follow(texts, node, node.data);
    if (wanted !== node.data) node.data = wanted;
  };

  const translatePlaceholder = (element: Element) => {
    const current = element.getAttribute(TRANSLATED_ATTRIBUTE);
    if (current === null) return;
    const wanted = follow(placeholders, element, current);
    if (wanted !== current) element.setAttribute(TRANSLATED_ATTRIBUTE, wanted);
  };

  const translateTree = (node: Node) => {
    if (node.nodeType === Node.TEXT_NODE) {
      translateText(node as Text);
      return;
    }
    if (node.nodeType === Node.ELEMENT_NODE) {
      translatePlaceholder(node as Element);
    }
    const walker = document.createTreeWalker(
      node,
      NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT,
    );
    for (let next = walker.nextNode(); next; next = walker.nextNode()) {
      if (next.nodeType === Node.TEXT_NODE) translateText(next as Text);
      else translatePlaceholder(next as Element);
    }
  };

  const observer = new MutationObserver((mutations) => {
    for (const mutation of mutations) {
      if (mutation.type === "characterData") {
        translateText(mutation.target as Text);
      } else if (mutation.type === "attributes") {
        translatePlaceholder(mutation.target as Element);
      } else {
        mutation.addedNodes.forEach(translateTree);
      }
    }
  });
  observer.observe(root, {
    subtree: true,
    childList: true,
    characterData: true,
    attributes: true,
    attributeFilter: [TRANSLATED_ATTRIBUTE],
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
