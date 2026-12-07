#!/usr/bin/env python3
"""Deterministically extract a user story from enterprise/prd/stories/*.md,
verify progress & prerequisites against origin/<base> delivery-status.yaml + git log + open PRs,
attach deterministic DDD section pointers, and optionally enrich with trusted GitHub issue comments.

Outputs:
  - $ARTIFACTS_DIR/story.md
  - $ARTIFACTS_DIR/story.json
  - stdout: compact JSON matching the load-story node output_format
"""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
from pathlib import Path

STORY_ID_RE = re.compile(r"\b((?:EN|US)-(?:[A-Z]{2,4}-)?\d{2})\b")
HEADING_RE = re.compile(r"^###\s+((?:EN|US)-[A-Z0-9-]+)\s+(.+?)\s*·\s*(P[0-3])\s*$")
TRUSTED_ASSOCIATIONS = {"OWNER", "MEMBER", "COLLABORATOR"}


def parse_status_yaml(text: str) -> dict[str, str]:
    """Parse delivery-status.yaml using stdlib only (tolerates quotes & inline comments)."""
    statuses: dict[str, str] = {}
    current_id: str | None = None
    for raw in text.splitlines():
        line = re.sub(r"\s+#.*$", "", raw).rstrip()
        m_id = re.match(r"^\s{2}((?:EN|US)-[A-Z0-9-]+):\s*$", line)
        if m_id:
            current_id = m_id.group(1).upper()
            continue
        if current_id:
            m_st = re.match(r"^\s{4}status:\s*['\"]?([a-z_]+)['\"]?\s*$", line)
            if m_st:
                statuses[current_id] = m_st.group(1)
    return statuses


def best_effort_fetch(base_branch: str) -> None:
    subprocess.run(
        ["git", "fetch", "--quiet", "origin", base_branch],
        capture_output=True,
        text=True,
        check=False,
    )


def resolve_git_ref(base_branch: str) -> str:
    for ref in (f"origin/{base_branch}", base_branch, "HEAD"):
        proc = subprocess.run(
            ["git", "rev-parse", "--verify", "--quiet", ref],
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode == 0:
            return ref
    return "HEAD"


def load_status_ledger(base_ref: str, local_path: Path) -> dict[str, str]:
    """Prefer ledger from origin/<base> (git show) so status matches remote base, fallback to workspace file."""
    rel = local_path.as_posix()
    if base_ref.startswith("origin/"):
        proc = subprocess.run(
            ["git", "show", f"{base_ref}:{rel}"],
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode == 0 and proc.stdout.strip():
            return parse_status_yaml(proc.stdout)
    if local_path.exists():
        return parse_status_yaml(local_path.read_text(encoding="utf-8"))
    return {}


def completed_stories_from_git(base_ref: str) -> set[str]:
    """Replay commits oldest-to-newest: [STORY_ID] adds to done, Revert removes it."""
    proc = subprocess.run(
        ["git", "log", base_ref, "--reverse", "--format=%s"],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return set()
    done: set[str] = set()
    for subject in proc.stdout.splitlines():
        ids = [m.upper() for m in re.findall(r"\[((?:EN|US)-(?:[A-Z]{2,4}-)?\d{2})\]", subject)]
        if not ids:
            continue
        if subject.startswith("Revert "):
            for sid in ids:
                done.discard(sid)
        else:
            for sid in ids:
                done.add(sid)
    return done


def origin_repo_slug() -> str:
    proc = subprocess.run(
        ["git", "remote", "get-url", "origin"],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return ""
    m = re.search(r"[:/]([^/:]+/[^/.]+?)(?:\.git)?$", proc.stdout.strip())
    return m.group(1) if m else ""


def open_prs_by_story() -> dict[str, int]:
    cmd = ["gh", "pr", "list", "--state", "open", "--limit", "100", "--json", "number,title"]
    slug = origin_repo_slug()
    if slug:
        cmd.extend(["--repo", slug])
    try:
        proc = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            check=False,
        )
    except FileNotFoundError:
        return {}
    if proc.returncode != 0:
        return {}
    try:
        prs = json.loads(proc.stdout)
    except json.JSONDecodeError:
        return {}
    mapping: dict[str, int] = {}
    for pr in prs:
        title = pr.get("title") or ""
        num = int(pr.get("number") or 0)
        for m in re.findall(r"\[((?:EN|US)-(?:[A-Z]{2,4}-)?\d{2})\]", title):
            mapping.setdefault(m.upper(), num)
    return mapping


def ddd_pointers_for_story(story_id: str) -> list[str]:
    sid = story_id.upper()
    pointers = [
        "enterprise/GLOSSARY.md（全系统统一领域术语，必读）",
        "enterprise/adr/（0001~0004 架构决策记录，必读）",
        "enterprise/design/opik-enterprise-design.md §1.2、§2.2、§3.1（全局范围、架构边界、技术选型、目录与 4 条 ArchUnit 规则，必读）",
    ]
    if sid == "EN-01":
        pointers.append("enterprise/prd/reference/capabilities.md（CAP-OPIK-AUTH、CAP-OPIK-FE）")
    elif sid == "EN-02" or sid.startswith(("US-AUTH-", "US-USR-")) or sid == "US-SET-01":
        pointers.append("enterprise/design/opik-enterprise-design.md §3.3 身份与会话 Identity")
    elif sid.startswith("US-AUD-"):
        pointers.append("enterprise/design/opik-enterprise-design.md §3.1.2 事件语义、§3.4 审计 Audit")
    elif sid == "US-ADM-02":
        pointers.append("enterprise/design/opik-enterprise-design.md §3.5 用量 Usage")
    elif sid in ("EN-04", "EN-06"):
        pointers.append("enterprise/prd/reference/ui.md（界面与多语言约定）")
    elif sid.startswith("US-ACC-"):
        pointers.append("enterprise/design/opik-enterprise-design.md §2.3 核心场景的业务协作")
        pointers.append("enterprise/prd/reference/ui.md（原有页面按角色冒烟清单）")
    else:
        pointers.append("enterprise/design/opik-enterprise-design.md §3.2 工作区与授权 Workspace")

    if sid in ("EN-03", "US-NAV-01", "US-NAV-02", "US-SA-04", "US-ROLE-01", "US-ROLE-04", "US-AUD-05"):
        pointers.append("enterprise/design/opik-permission-mapping.md（Opik 接口权限对照表）")
    return pointers


def index_all_stories(stories_dir: Path) -> dict[str, dict]:
    catalog: dict[str, dict] = {}
    for md_file in sorted(stories_dir.glob("*.md")):
        if md_file.name == "README.md":
            continue
        lines = md_file.read_text(encoding="utf-8").splitlines()
        headings: list[tuple[int, str, str, str]] = []
        for idx, line in enumerate(lines):
            m = HEADING_RE.match(line.strip())
            if m:
                headings.append((idx, m.group(1).upper(), m.group(2).strip(), m.group(3).strip()))
        for start_idx, sid, title, priority in headings:
            end_idx = len(lines)
            for idx in range(start_idx + 1, len(lines)):
                if lines[idx].startswith("### ") or lines[idx].startswith("## "):
                    end_idx = idx
                    break
            body = "\n".join(lines[start_idx:end_idx]).strip()
            prereqs: list[str] = []
            m_pre = re.search(r"\*\*前置故事\*\*[：:]\s*(.+)", body)
            if m_pre:
                raw_pre = m_pre.group(1).strip()
                if raw_pre not in ("无", "—", "-"):
                    prereqs = [s.upper() for s in STORY_ID_RE.findall(raw_pre)]
            gherkin_blocks = re.findall(r"```gherkin\s*(.*?)```", body, flags=re.DOTALL)
            scenario_count = sum(
                len(re.findall(r"^\s*Scenario(?: Outline)?:", blk, flags=re.MULTILINE))
                for blk in gherkin_blocks
            )
            catalog[sid] = {
                "story_id": sid,
                "title": title,
                "priority": priority,
                "source_file": str(md_file.as_posix()),
                "prerequisites": prereqs,
                "scenario_count": scenario_count,
                "body": body,
            }
    return catalog


def fetch_github_issue(issue_number: str) -> dict | None:
    num = re.sub(r"[^0-9]", "", issue_number or "")
    if not num:
        return None
    try:
        # Note: `gh issue view --json` does NOT expose top-level authorAssociation;
        # comments include authorAssociation, and we query issue author_association via `gh api`.
        proc = subprocess.run(
            ["gh", "issue", "view", num, "--json", "number,title,body,url,labels,comments"],
            capture_output=True,
            text=True,
            check=False,
        )
    except FileNotFoundError:
        sys.stderr.write("Warning: 未安装 gh CLI，跳过 GitHub Issue 拉取，继续以本地 PRD 为真源。\n")
        return None
    if proc.returncode != 0:
        sys.stderr.write(f"Warning: 无法读取 GitHub Issue #{num}（{proc.stderr.strip()}），继续以本地 PRD 为真源。\n")
        return None
    data = json.loads(proc.stdout)

    # Fetch top-level author_association fail-closed (default untrusted if lookup fails)
    assoc = ""
    api_proc = subprocess.run(
        ["gh", "api", f"repos/{{owner}}/{{repo}}/issues/{num}", "--jq", ".author_association"],
        capture_output=True,
        text=True,
        check=False,
    )
    if api_proc.returncode == 0:
        assoc = api_proc.stdout.strip().upper()
    data["authorAssociation"] = assoc
    return data


def extract_valid_story_id(text: str, valid_ids: set[str]) -> str:
    for m in STORY_ID_RE.findall(text.upper()):
        if m in valid_ids:
            return m
    return ""


def main() -> int:
    artifacts_dir = Path(os.environ.get("ARTIFACTS_DIR", "."))
    artifacts_dir.mkdir(parents=True, exist_ok=True)
    base_branch = os.environ.get("BASE_BRANCH") or "main"
    best_effort_fetch(base_branch)
    base_ref = resolve_git_ref(base_branch)

    stories_dir = Path("enterprise/prd/stories")
    catalog = index_all_stories(stories_dir)
    valid_ids = set(catalog.keys())

    raw_story = (os.environ.get("INPUTS_STORY") or "").strip()
    raw_issue = (os.environ.get("INPUTS_ISSUE") or "").strip()
    raw_args = (os.environ.get("ARGUMENTS") or "").strip()

    story_id = extract_valid_story_id(raw_story, valid_ids) or extract_valid_story_id(raw_args, valid_ids)

    issue_num = ""
    if raw_issue:
        m_num = re.search(r"(\d+)", raw_issue)
        if m_num:
            issue_num = m_num.group(1)
    elif raw_args:
        m_hash = re.search(r"#(\d+)", raw_args)
        if m_hash:
            issue_num = m_hash.group(1)
        elif not story_id and re.fullmatch(r"\d+", raw_args):
            issue_num = raw_args

    issue_data = fetch_github_issue(issue_num) if issue_num else None

    if not story_id and issue_data:
        combined = f"{issue_data.get('title', '')}\n{issue_data.get('body', '')}"
        story_id = extract_valid_story_id(combined, valid_ids)

    if not story_id or story_id not in catalog:
        sys.stderr.write(
            "未识别到有效的用户故事编号（如 EN-01、US-WS-01）。\n"
            "用法示例：archon workflow run opik-story-deliver \"US-WS-01\" "
            "或 --input story=US-WS-01 [--input issue=12]\n"
        )
        return 1

    story = catalog[story_id]
    ledger = load_status_ledger(base_ref, Path("enterprise/delivery-status.yaml"))
    git_done = completed_stories_from_git(base_ref)
    done_set = {k for k, v in ledger.items() if v == "done"} | git_done
    open_prs = open_prs_by_story()

    if story_id in done_set:
        story_status = "done"
    elif story_id in open_prs:
        story_status = "in_review"
    else:
        story_status = ledger.get(story_id, "pending")

    missing_prereqs = [p for p in story["prerequisites"] if p not in done_set]
    has_missing_prereqs = len(missing_prereqs) > 0

    gate_reasons: list[str] = []
    if story_status == "done":
        gate_reasons.append(f"故事 {story_id} 在账本或 {base_ref} 中已标记完成（done），重复执行可能造成返工。")
    if story_status == "in_review":
        gate_reasons.append(f"故事 {story_id} 已有未合并的在审 PR #{open_prs[story_id]}。")
    if has_missing_prereqs:
        gate_reasons.append(
            f"前置故事尚未完成：{', '.join(missing_prereqs)}（校验基准：{base_ref} 账本 + git log）。"
        )

    needs_entry_gate = len(gate_reasons) > 0
    entry_gate_reason = "\n".join(f"- {r}" for r in gate_reasons)
    pointers = ddd_pointers_for_story(story_id)

    md_parts = [
        f"# {story['story_id']} {story['title']} ({story['priority']})",
        "",
        f"- **PRD 来源**：`{story['source_file']}`",
        f"- **当前状态**：`{story_status}`（检查来源：`{base_ref}` 账本 + git log + 在审 PR）",
        f"- **前置故事**：{', '.join(story['prerequisites']) if story['prerequisites'] else '无'}",
        f"- **缺失前置**：{', '.join(missing_prereqs) if missing_prereqs else '无（全部满足）'}",
        f"- **Gherkin 场景数**：{story['scenario_count']}",
    ]
    if issue_data:
        md_parts.append(f"- **关联 Issue**：#{issue_data['number']} {issue_data['url']}")

    md_parts.extend(["", "## 建议优先查阅的架构与设计路标", ""])
    for p in pointers:
        md_parts.append(f"- {p}")

    md_parts.extend(["", "## PRD 故事原文（唯一真源）", "", story["body"]])

    if issue_data:
        # Fail-closed: ONLY trust issue body & comments from OWNER / MEMBER / COLLABORATOR
        assoc = (issue_data.get("authorAssociation") or "").upper()
        if assoc in TRUSTED_ASSOCIATIONS:
            md_parts.extend(
                [
                    "",
                    f"## 关联 GitHub Issue 补充说明与拍板记录（已校验维护者身份：{assoc}）",
                    "",
                    issue_data.get("body") or "（无正文）",
                ]
            )
        trusted_comments = [
            c
            for c in (issue_data.get("comments") or [])
            if (c.get("authorAssociation") or "").upper() in TRUSTED_ASSOCIATIONS
        ]
        if trusted_comments:
            md_parts.append("\n### Issue 维护者评论\n")
            for c in trusted_comments:
                author = (c.get("author") or {}).get("login", "unknown")
                role = c.get("authorAssociation", "")
                md_parts.append(f"**@{author} ({role})**:\n\n{c.get('body', '')}\n\n---")

    (artifacts_dir / "story.md").write_text("\n".join(md_parts) + "\n", encoding="utf-8")

    result = {
        "story_id": story["story_id"],
        "title": story["title"],
        "priority": story["priority"],
        "source_file": story["source_file"],
        "base_branch": base_ref,
        "story_status": story_status,
        "prerequisites": story["prerequisites"],
        "missing_prerequisites": missing_prereqs,
        "has_missing_prereqs": has_missing_prereqs,
        "needs_entry_gate": needs_entry_gate,
        "entry_gate_reason": entry_gate_reason,
        "scenario_count": story["scenario_count"],
        "issue_number": int(issue_data["number"]) if issue_data else 0,
        "issue_url": issue_data["url"] if issue_data else "",
    }
    (artifacts_dir / "story.json").write_text(
        json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(result, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
