#!/usr/bin/env python3
"""Deterministically parse enterprise/prd/reference/delivery.md for a given wave:
- Best-effort fetches origin/<base> and reads delivery-status.yaml from origin/<base>
- Replays git log oldest-to-newest so Revert commits remove reverted stories from done
- Excludes stories with open PRs via gh pr list
- Checks external prerequisites AND previous priority closure (P0 -> P1 -> P2 -> P3)
- Computes global ready_frontier

Outputs JSON matching opik-wave-run plan-wave node output_format.
"""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
from pathlib import Path

STORY_ID_RE = re.compile(r"\b((?:EN|US)-(?:[A-Z]{2,4}-)?\d{2})\b")
PRIORITY_ORDER = ["P0", "P1", "P2", "P3"]


def parse_status_yaml(text: str) -> dict[str, str]:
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


def parse_story_index(delivery_path: Path) -> dict[str, dict]:
    index: dict[str, dict] = {}
    in_index = False
    for line in delivery_path.read_text(encoding="utf-8").splitlines():
        if "<!-- story-index:begin -->" in line:
            in_index = True
            continue
        if "<!-- story-index:end -->" in line:
            break
        if in_index and line.strip().startswith("|"):
            cols = [c.strip() for c in line.strip().strip("|").split("|")]
            if len(cols) >= 5 and re.match(r"^(EN|US)-", cols[0]):
                sid = cols[0].upper()
                index[sid] = {
                    "priority": cols[2].upper(),
                    "prereqs": [] if cols[4] in ("—", "-", "无") else [
                        x.upper() for x in STORY_ID_RE.findall(cols[4])
                    ],
                }
    return index


def extract_wave_number(raw_wave: str, raw_args: str) -> int | None:
    if raw_wave:
        m = re.search(r"(\d{1,2})", raw_wave)
        if m:
            return int(m.group(1))
    if raw_args:
        # Match explicit "wave N", "波次 N", "第 N 波", or standalone "W5" (not inside US-OVW-01)
        patterns = [
            r"(?:wave|波次)\s*[-:#]?\s*(\d{1,2})\b",
            r"第\s*(\d{1,2})\s*波",
            r"(?<![A-Za-z-])w\s*[-:#]?\s*(\d{1,2})\b",
        ]
        for pat in patterns:
            m = re.search(pat, raw_args, flags=re.IGNORECASE)
            if m:
                return int(m.group(1))
        if re.fullmatch(r"\d{1,2}", raw_args.strip()):
            return int(raw_args.strip())
    return None


def parse_wave(
    delivery_path: Path, target_wave: int, done_set: set[str], open_prs: dict[str, int], base_ref: str
) -> dict | None:
    lines = delivery_path.read_text(encoding="utf-8").splitlines()
    story_index = parse_story_index(delivery_path)
    in_order_section = False
    for line in lines:
        if line.strip().startswith("## 实施顺序"):
            in_order_section = True
            continue
        if in_order_section and line.strip().startswith("## "):
            break
        if not in_order_section or not line.strip().startswith("|"):
            continue

        cols = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cols) < 3:
            continue
        wave_col, stories_col, demo_col = cols[0], cols[1], cols[2]
        m_wave = re.fullmatch(r"\**(\d+)\**", wave_col)
        if not m_wave or int(m_wave.group(1)) != target_wave:
            continue

        is_milestone = wave_col.startswith("**") and wave_col.endswith("**")
        all_stories = STORY_ID_RE.findall(stories_col)
        done_stories = [s for s in all_stories if s in done_set]
        in_review_stories = [s for s in all_stories if s not in done_set and s in open_prs]
        remaining = [s for s in all_stories if s not in done_set and s not in open_prs]
        wave_set = set(all_stories)

        missing_external: list[str] = []
        for s in remaining:
            for p in story_index.get(s, {}).get("prereqs", []):
                if p not in done_set and p not in wave_set and p not in missing_external:
                    missing_external.append(p)

        wave_priorities = {story_index.get(s, {}).get("priority", "P0") for s in all_stories}
        unclosed_prior_prio: list[str] = []
        for wp in sorted(wave_priorities):
            if wp in PRIORITY_ORDER:
                idx = PRIORITY_ORDER.index(wp)
                for earlier in PRIORITY_ORDER[:idx]:
                    undone_earlier = [
                        sid
                        for sid, meta in story_index.items()
                        if meta["priority"] == earlier and sid not in done_set
                    ]
                    if undone_earlier:
                        unclosed_prior_prio.append(f"{earlier} 仍有 {len(undone_earlier)} 个故事未完成")

        gate_notes: list[str] = []
        if missing_external:
            gate_notes.append(f"外部前置未完成：{', '.join(missing_external)}")
        if unclosed_prior_prio:
            gate_notes.append("前一优先级尚未全部闭环：" + "；".join(unclosed_prior_prio))

        has_missing_prereqs = len(gate_notes) > 0
        prereq_warning = "\n".join(f"- {n}" for n in gate_notes)

        is_serial_chain = "→" in stories_col and len(remaining) > 1
        mode = "serial" if is_serial_chain else "parallel"
        ready_frontier = [
            sid
            for sid, meta in story_index.items()
            if sid not in done_set and sid not in open_prs and all(d in done_set for d in meta["prereqs"])
        ]

        return {
            "wave": target_wave,
            "base_branch": base_ref,
            "stories": remaining,
            "remaining_count": len(remaining),
            "done_stories": done_stories,
            "in_review_stories": in_review_stories,
            "missing_prerequisites": missing_external,
            "has_missing_prereqs": has_missing_prereqs,
            "prereq_warning": prereq_warning,
            "ready_frontier": ready_frontier,
            "mode": mode,
            "is_milestone": is_milestone,
            "all_done": len(done_stories) == len(all_stories),
            "next_story": remaining[0] if remaining else "",
            "demo_goal": demo_col,
            "summary": (
                f"Wave {target_wave}（{'串行链' if mode == 'serial' else '可并行'}，"
                f"{'优先级闭环里程碑，' if is_milestone else ''}"
                f"已完成 {len(done_stories)}/{len(all_stories)}，在审 {len(in_review_stories)}，待派发 {len(remaining)}："
                f"{(' → '.join(remaining) if mode == 'serial' else '、'.join(remaining)) or '无'}）"
            ),
        }
    return None


def main() -> int:
    raw_wave = (os.environ.get("INPUTS_WAVE") or "").strip()
    raw_args = (os.environ.get("ARGUMENTS") or "").strip()
    base_branch = os.environ.get("BASE_BRANCH") or "main"
    best_effort_fetch(base_branch)
    base_ref = resolve_git_ref(base_branch)

    wave_num = extract_wave_number(raw_wave, raw_args)
    if wave_num is None:
        sys.stderr.write(
            "未识别到波次编号（1-16）。用法示例：archon workflow run opik-wave-run --input wave=5 或 \"第 5 波\"\n"
        )
        return 1

    delivery_path = Path("enterprise/prd/reference/delivery.md")
    if not delivery_path.exists():
        sys.stderr.write(f"未找到交付计划文件：{delivery_path}\n")
        return 1

    ledger = load_status_ledger(base_ref, Path("enterprise/delivery-status.yaml"))
    done_set = {k for k, v in ledger.items() if v == "done"} | completed_stories_from_git(base_ref)
    open_prs = open_prs_by_story()

    parsed = parse_wave(delivery_path, wave_num, done_set, open_prs, base_ref)
    if not parsed:
        sys.stderr.write(f"在 {delivery_path} 中未找到 Wave {wave_num}。\n")
        return 1

    artifacts_dir = Path(os.environ.get("ARTIFACTS_DIR", "."))
    artifacts_dir.mkdir(parents=True, exist_ok=True)
    (artifacts_dir / "wave-plan.json").write_text(
        json.dumps(parsed, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(parsed, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
