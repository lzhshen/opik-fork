import {
  type AnyRoute,
  createRootRoute,
  createRoute,
} from "@tanstack/react-router";
import { describe, expect, it } from "vitest";

import manifest from "./manifest";

const pathOf = (route: AnyRoute) => (route.options as { path?: string }).path;

const collectRoutes = () => {
  const workspaceGuard = createRoute({
    id: "workspaceGuard",
    getParentRoute: () => createRootRoute(),
  });
  return {
    workspaceGuard,
    routes: manifest.routes?.({ workspaceGuard }) ?? [],
  };
};

describe("enterprise plugin manifest", () => {
  it("is activated by BUILD_PLUGINS=enterprise", () => {
    expect(manifest.name).toBe("enterprise");
  });

  it("registers the login page under the workspace guard", () => {
    const { workspaceGuard, routes } = collectRoutes();

    const login = routes.find((route) => pathOf(route) === "/login");
    expect(login).toBeDefined();
    expect(login?.options.getParentRoute?.()).toBe(workspaceGuard);
  });

  it("keeps routes in alphabetical path order", () => {
    const paths = collectRoutes().routes.map(pathOf);

    expect(paths).toEqual([...paths].sort());
  });
});
