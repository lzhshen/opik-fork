import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";

import { Input } from "@/ui/input";
import { Employee, searchAdmissibleEmployees } from "../api";
import { useMessages } from "../i18n";

type EmployeeSearchProps = {
  /** The input's id, for the label pointing at it. */
  id: string;
  onPick: (employee: Employee) => void;
  /** Shown while nothing has been typed. */
  hint?: string;
  /** Employees the dialog cannot take, left out of what is found. */
  excluded?: (employee: Employee) => boolean;
  /** A tag beside an employee found, e.g. the role they already hold. */
  tagOf?: (employee: Employee) => string | undefined;
};

/**
 * Searches the employee directory (CAP-DIR) for people who can be put into a workspace, platform admins left out; at
 * most six are offered. "No employees found" and "the directory is unavailable" are told apart.
 */
const EmployeeSearch: React.FC<EmployeeSearchProps> = ({
  id,
  onPick,
  hint,
  excluded = () => false,
  tagOf = () => undefined,
}) => {
  const { workspaces } = useMessages();
  const [keyword, setKeyword] = useState("");
  const trimmed = keyword.trim();
  const { data } = useQuery({
    queryKey: ["enterprise", "admissible-employees", trimmed],
    queryFn: () => searchAdmissibleEmployees(trimmed),
    enabled: trimmed !== "",
  });
  const found =
    data === undefined || data === "unavailable"
      ? data
      : data.filter((employee) => !excluded(employee));

  return (
    <>
      <Input
        id={id}
        value={keyword}
        placeholder={workspaces.searchEmployees}
        onChange={(event) => setKeyword(event.target.value)}
      />
      {trimmed === "" ? (
        hint && <p className="comet-body-xs text-muted-slate">{hint}</p>
      ) : found === "unavailable" ? (
        <p role="alert" className="comet-body-xs text-destructive">
          {workspaces.directoryUnavailable}
        </p>
      ) : found?.length === 0 ? (
        <p className="comet-body-s px-2 py-3 text-center text-muted-slate">
          {workspaces.noEmployees}
        </p>
      ) : (
        <ul className="max-h-44 overflow-y-auto rounded border">
          {found?.slice(0, 6).map((employee) => {
            const tag = tagOf(employee);
            return (
              <li key={employee.account}>
                <button
                  type="button"
                  className="flex w-full items-center gap-2 px-3 py-2 text-left hover:bg-muted"
                  onClick={() => onPick(employee)}
                >
                  <span className="flex grow flex-col">
                    <span className="comet-body-s-accented">
                      {employee.name}
                    </span>
                    <span className="comet-body-xs text-muted-slate">
                      {employee.account} · {employee.department}
                    </span>
                  </span>
                  {tag && (
                    <span className="comet-body-xs rounded bg-muted px-1.5 py-0.5 text-muted-slate">
                      {tag}
                    </span>
                  )}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
};

export default EmployeeSearch;
