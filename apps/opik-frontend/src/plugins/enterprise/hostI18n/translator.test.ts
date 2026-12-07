import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { HostTranslator, installHostTranslator } from "./translator";

// The translator reacts to the page changing, as MutationObserver reports it: after the current task.
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

let page: HTMLElement;
let translator: HostTranslator | null;

beforeEach(() => {
  page = document.createElement("main");
  document.body.appendChild(page);
  translator = null;
});

afterEach(() => {
  translator?.uninstall();
  page.remove();
  vi.restoreAllMocks();
});

const open = (html: string, locale: "zh" | "en" = "zh") => {
  page.innerHTML = html;
  translator = installHostTranslator(page, locale);
};

describe("EN-06 AC-3: what Opik renders later follows the language, and English comes back whole", () => {
  it("translates a dialog, a table header and a search box rendered after the page opened, and restores them in English", async () => {
    open("<h1>Projects</h1>");

    page.insertAdjacentHTML(
      "beforeend",
      `<div role="dialog"><button>Create project</button></div>
       <table><thead><tr><th>Last updated</th></tr></thead></table>
       <input placeholder="Search by name" />`,
    );
    await settle();

    expect(page.querySelector("h1")!.textContent).toBe("项目");
    expect(page.querySelector("button")!.textContent).toBe("新建项目");
    expect(page.querySelector("th")!.textContent).toBe("最近更新");
    expect(page.querySelector("input")!.placeholder).toBe("按名称搜索");

    translator!.setLocale("en");

    expect(page.querySelector("h1")!.textContent).toBe("Projects");
    expect(page.querySelector("button")!.textContent).toBe("Create project");
    expect(page.querySelector("th")!.textContent).toBe("Last updated");
    expect(page.querySelector("input")!.placeholder).toBe("Search by name");
  });

  it("keeps up with Opik changing a translated word, in both languages", async () => {
    open("<h1>Projects</h1>");
    const title = page.querySelector("h1")!.firstChild as Text;

    title.data = "Datasets";
    await settle();
    expect(title.data).toBe("数据集");

    translator!.setLocale("en");
    expect(title.data).toBe("Datasets");
  });

  it("leaves the page alone once uninstalled", async () => {
    open("<h1>Projects</h1>");
    translator!.uninstall();
    const consoleError = vi.spyOn(console, "error");

    page.insertAdjacentHTML("beforeend", "<button>Create project</button>");
    await settle();

    expect(page.querySelector("button")!.textContent).toBe("Create project");
    expect(consoleError).not.toHaveBeenCalled();
  });
});

describe("EN-06 AC-4: words missing from the glossary stay in English", () => {
  it("translates only the glossary's words; the explanation stays English and the button still works, without console errors", async () => {
    const consoleError = vi.spyOn(console, "error");
    const onCreate = vi.fn();
    open(
      `<h1>Projects</h1>
       <p>This explanation is not in the glossary.</p>
       <button>Create project</button>`,
    );
    page.querySelector("button")!.addEventListener("click", onCreate);
    await settle();

    expect(page.querySelector("h1")!.textContent).toBe("项目");
    expect(page.querySelector("p")!.textContent).toBe(
      "This explanation is not in the glossary.",
    );
    page.querySelector("button")!.click();
    expect(onCreate).toHaveBeenCalledTimes(1);
    expect(consoleError).not.toHaveBeenCalled();
  });
});

describe("EN-06 AC-5: people's data is never translated", () => {
  it.each([
    [
      "a sentence that merely contains a glossary word",
      "<p>Projects 怎么建</p>",
      "p",
      "Projects 怎么建",
    ],
    [
      "a sentence starting with a glossary phrase",
      "<p>Create project for support-agent</p>",
      "p",
      "Create project for support-agent",
    ],
    [
      "a table data cell",
      "<table><tbody><tr><td>Projects</td></tr></tbody></table>",
      "td",
      "Projects",
    ],
    [
      "text inside a table data cell's markup",
      "<table><tbody><tr><td><span>Logs</span></td></tr></tbody></table>",
      "span",
      "Logs",
    ],
    ["a text area", "<textarea>Logs</textarea>", "textarea", "Logs"],
    [
      "an editable region",
      '<div contenteditable="true">Projects</div>',
      "div",
      "Projects",
    ],
    ["code", "<code>Projects</code>", "code", "Projects"],
    ["preformatted text", "<pre>Logs</pre>", "pre", "Logs"],
  ])(
    "keeps %s as it is, on the page and when rendered later",
    async (_, html, selector, data) => {
      open(html);
      page.insertAdjacentHTML("beforeend", html);
      await settle();

      expect(
        [...page.querySelectorAll(selector)].map((each) => each.textContent),
      ).toEqual([data, data]);
    },
  );

  it("keeps what is typed in a search box, even a glossary word", async () => {
    open('<input value="Projects" placeholder="Search by name" />');
    await settle();
    const input = page.querySelector("input")!;

    expect(input.placeholder).toBe("按名称搜索");
    expect(input.value).toBe("Projects");
  });
});
