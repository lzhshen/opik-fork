import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import en from "./i18n/en/userMenu";
import zh from "./i18n/zh/userMenu";
import { ADMIN, LI_NA, fakeEnterpriseApi } from "./testing/fakeEnterpriseApi";
import UserMenu from "./UserMenu";

afterEach(() => {
  vi.unstubAllGlobals();
});

const openMenu = async () => {
  fireEvent.click(await screen.findByRole("button", { name: /.+/ }));
};

describe("enterprise user menu", () => {
  it("shows the built-in admin as platform admin (AC-3)", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
    });
    render(<UserMenu />);

    await openMenu();

    expect(screen.getByText(zh.platformAdmin)).toBeInTheDocument();
  });

  it("uses the English label under the English locale", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
    });
    render(<UserMenu locale="en" />);

    await openMenu();

    expect(screen.getByText("Platform Admin")).toBeInTheDocument();
  });

  it("shows an employee's name, account, department and member role", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    render(<UserMenu />);

    await openMenu();

    expect(screen.getAllByText("李娜").length).toBeGreaterThan(0);
    expect(screen.getByText("li.na · 研发 · Agent 组")).toBeInTheDocument();
    expect(screen.getByText(zh.member)).toBeInTheDocument();
    expect(screen.queryByText(zh.platformAdmin)).not.toBeInTheDocument();
  });

  it("renders nothing without a session", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
    });
    const { container } = render(<UserMenu />);

    await vi.waitFor(() => expect(fetchSpy).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });

  it("has an English entry for every Chinese entry and vice versa", () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(zh).sort());
  });
});
