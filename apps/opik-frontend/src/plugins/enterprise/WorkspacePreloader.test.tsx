import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import WorkspacePreloader from "./WorkspacePreloader";

describe("enterprise WorkspacePreloader", () => {
  it("short-circuits to the login page and never renders the workspace (ADR-0003)", () => {
    render(
      <WorkspacePreloader>
        <div data-testid="workspace-content">workspace</div>
      </WorkspacePreloader>,
    );

    expect(
      screen.getByRole("heading", { name: "登录 Opik 企业版" }),
    ).toBeInTheDocument();
    expect(screen.queryByTestId("workspace-content")).not.toBeInTheDocument();
  });
});
