import { render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// Stand-in for Opik's own Projects page, which has no translations until EN-06.
const HostProjectsPage = () => <h1>Projects</h1>;

describe("Opik's own pages next to the enterprise plugin", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("keeps the Projects title in English while the plugin UI is Chinese", async () => {
    const consoleError = vi.spyOn(console, "error");
    vi.resetModules();
    const { default: UserMenu } = await import("./UserMenu");

    render(
      <>
        <UserMenu />
        <HostProjectsPage />
      </>,
    );
    expect(
      screen.getByRole("button", { name: "打开用户菜单" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: "Projects" }),
    ).toBeInTheDocument();
    expect(consoleError).not.toHaveBeenCalled();
  });
});
