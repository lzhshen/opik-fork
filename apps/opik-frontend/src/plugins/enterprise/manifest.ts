import { createRoute } from "@tanstack/react-router";

import { definePlugin } from "@/lib/plugins";
import LoginPage from "./login/LoginPage";

// Keep routes in alphabetical path order: parallel stories append here.
export default definePlugin({
  name: "enterprise",
  routes: ({ workspaceGuard }) => [
    createRoute({
      path: "/login",
      getParentRoute: () => workspaceGuard,
      component: LoginPage,
    }),
  ],
});
