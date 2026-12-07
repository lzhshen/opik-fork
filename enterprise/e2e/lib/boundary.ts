import { execFileSync } from "node:child_process";
import path from "node:path";

const REPO_ROOT = path.resolve(__dirname, "../../..");

const ALLOWED_PREFIXES = ["enterprise/", "apps/opik-frontend/src/plugins/enterprise/"];

// Updated on main only after a story's PR merges; a story branch must never touch it.
const DELIVERY_LEDGER = "enterprise/delivery-status.yaml";

/** Paths that fall outside enterprise/ and the enterprise frontend plugin, in input order. */
export const findBoundaryViolations = (paths: string[]): string[] =>
  paths.filter(
    (file) => file === DELIVERY_LEDGER || !ALLOWED_PREFIXES.some((prefix) => file.startsWith(prefix)),
  );

const git = (...args: string[]): string =>
  execFileSync("git", args, { cwd: REPO_ROOT, encoding: "utf8" }).trim();

const tryGit = (...args: string[]): string | undefined => {
  try {
    return git(...args) || undefined;
  } catch {
    return undefined;
  }
};

/**
 * The upstream baseline to compare against. UPSTREAM_BASELINE names it explicitly (an upstream 2.4.x tag or
 * commit); otherwise it is where this branch left main, which carries upstream Opik plus already-merged
 * enterprise work. Fails closed: never falls back to comparing HEAD with itself.
 */
export const resolveBaseline = (): string => {
  const explicit = process.env.UPSTREAM_BASELINE;
  if (explicit) {
    const commit = tryGit("rev-parse", "--verify", `${explicit}^{commit}`);
    if (!commit) throw new Error(`UPSTREAM_BASELINE '${explicit}' is not a commit in this repository`);
    return commit;
  }
  const base = tryGit("merge-base", "origin/main", "HEAD") ?? tryGit("merge-base", "main", "HEAD");
  if (!base) throw new Error("Cannot resolve the baseline: set UPSTREAM_BASELINE or fetch origin/main");
  return base;
};

/** Committed, uncommitted and untracked paths that differ from the baseline (no rename detection). */
export const changedPathsSince = (baseline: string): string[] => {
  const lines = [
    git("diff", "--no-renames", "--name-only", baseline, "HEAD"),
    git("diff", "--no-renames", "--name-only", baseline),
    git("ls-files", "--others", "--exclude-standard"),
  ]
    .join("\n")
    .split("\n")
    .filter(Boolean);
  return [...new Set(lines)].sort();
};
