#!/usr/bin/env python3
"""
Validate and repair the simplified Chinese mirror of the exported Markdown docs.

`docs-md/` is a flat export of the published site: pages link to each other with
relative `.md` paths, images sit in `docs-md/_assets/images/`, and in-page heading
anchors use GitHub-style slugs. `docs-md/zh-CN/` mirrors that layout one directory
deeper, so relative targets must be re-emitted from the Chinese page and heading
anchors must be remapped to the Chinese heading at the same position.

Every link target is derived from the English page rather than from the existing
Chinese file, so the repair is idempotent and recovers from earlier rewrites.

Usage:
    python fix_zh_cn_links.py            # repair in place, then report
    python fix_zh_cn_links.py --check    # report only, exit 1 on any problem
"""

import argparse
import difflib
import os
import re
import sys
from pathlib import Path

DOCS = Path(__file__).resolve().parents[1] / "docs-md"
LANG = "zh-CN"

FENCE = re.compile(r"^\s*(```|~~~)")
HEADING = re.compile(r"^(#{1,6})\s+(.*?)\s*$")
MD_LINK = re.compile(r"(!?)\[((?:\\.|[^\]\\])*)\]\(([^)]*)\)")
INLINE_CODE = re.compile(r"`[^`\n]*`")
EXTERNAL = ("http://", "https://", "mailto:", "data:", "cursor:", "tel:")

problems = []
pending = []
anchors = {}
english_headings = {}


def prose_lines(text):
    """Yield (index, line, inside_code_fence)."""
    inside = False
    for index, line in enumerate(text.split("\n")):
        if FENCE.match(line):
            inside = not inside
            yield index, line, True
        else:
            yield index, line, inside


def split_target(value):
    """Split `target "title"` into (target_end_offset, target) — title text is prose."""
    value = value.strip()
    if value.endswith('"') and ' "' in value:
        return value.rsplit(' "', 1)[0]
    return value


def links_of(text):
    """Map line index -> list of (start, end, target) for prose Markdown links."""
    found = {}
    for index, line, in_code in prose_lines(text):
        if in_code:
            continue
        masked = INLINE_CODE.sub(lambda m: " " * len(m.group(0)), line)
        entries = []
        for match in MD_LINK.finditer(masked):
            raw = match.group(3)
            entries.append((match.start(3), match.start(3) + len(split_target(raw)), split_target(raw)))
        found[index] = entries
    return found


def slug(heading):
    """GitHub-compatible heading slug; matches the exported English anchors."""
    value = re.sub(r"`", "", heading.strip().lower())
    value = re.sub(r"[^\w\s-]", "", value, flags=re.UNICODE)
    return re.sub(r"\s+", "-", value.strip())


def heading_slugs(text):
    slugs = []
    for _, line, in_code in prose_lines(text):
        if in_code:
            continue
        match = HEADING.match(line)
        if match:
            slugs.append(slug(match.group(2)))
    return slugs


def anchor_map(english_path, chinese_path):
    source = [(len(m.group(1)), slug(m.group(2))) for _, line, in_code in prose_lines(
        english_path.read_text(encoding="utf-8")) if not in_code and (m := HEADING.match(line))]
    target = [(len(m.group(1)), slug(m.group(2))) for _, line, in_code in prose_lines(
        chinese_path.read_text(encoding="utf-8")) if not in_code and (m := HEADING.match(line))]

    # Align on the heading level sequence: the mirror drops some headings
    # (for example card-style link headings), so positions do not line up.
    mapping = {}
    matcher = difflib.SequenceMatcher(a=[lvl for lvl, _ in source], b=[lvl for lvl, _ in target], autojunk=False)
    for tag, i1, i2, j1, j2 in matcher.get_opcodes():
        if tag == "equal":
            for offset in range(i2 - i1):
                mapping.setdefault(source[i1 + offset][1], target[j1 + offset][1])
        elif tag == "replace":
            for offset in range(min(i2 - i1, j2 - j1)):
                mapping.setdefault(source[i1 + offset][1], target[j1 + offset][1])
    return mapping


def load_pairs():
    pairs = {}
    for path in sorted(DOCS.rglob("*.md")):
        relative = path.relative_to(DOCS)
        if relative.parts[0] == LANG:
            continue
        chinese = DOCS / LANG / relative
        if chinese.exists():
            pairs[relative.as_posix()] = chinese
    return pairs


def resolve_target(link, english_dir):
    """Chinese-mirror target of a relative Markdown link, or None."""
    path = link.split("#", 1)[0]
    if not path or path.startswith("/"):
        return None
    target = (english_dir / path).resolve()
    if not target.exists():
        pending.append(f"target page not translated yet: {path}")
        return None
    try:
        relative = target.relative_to(DOCS.resolve())
    except ValueError:
        problems.append(f"link escapes docs root: {path}")
        return None
    mirror = DOCS / LANG / relative
    return mirror if mirror.exists() else target


def translate_anchor(english_relative, anchor):
    if english_relative not in anchors:
        pending.append(f"anchor target not translated yet: {english_relative}")
        return None
    english_slugs = english_headings.get(english_relative, [])
    if anchor not in english_slugs:
        # The English page already has no such heading; keep the link untouched
        # instead of inventing a target the source never had.
        return None
    mapped = anchors[english_relative].get(anchor)
    if mapped is None:
        problems.append(f"unresolved anchor #{anchor} in {english_relative}")
        return None
    return mapped


def flat_links(links_by_line):
    """Flatten per-line link positions into document order."""
    return [
        (index, start, end, target)
        for index in sorted(links_by_line)
        for start, end, target in links_by_line[index]
    ]


def repair(relative, chinese_path, apply):
    english_path = DOCS / relative
    english = english_path.read_text(encoding="utf-8")
    chinese = chinese_path.read_text(encoding="utf-8")
    english_links = flat_links(links_of(english))
    chinese_links = flat_links(links_of(chinese))
    english_dir = english_path.parent
    chinese_dir = chinese_path.parent

    if len(english_links) != len(chinese_links):
        problems.append(
            f"{relative}: link count differs (source {len(english_links)}, mirror {len(chinese_links)})"
        )
        return 0

    lines = chinese.split("\n")
    changed = 0
    replacements = {}
    for (_, _, _, source_target), (index, start, end, current) in zip(english_links, chinese_links):
        if not source_target or source_target.startswith(EXTERNAL):
            continue
        if source_target.startswith("#"):
            mapped = translate_anchor(relative, source_target[1:])
            fixed = None if mapped is None else "#" + mapped
        else:
            target = resolve_target(source_target, english_dir)
            if target is None:
                continue
            resolved = os.path.relpath(target, chinese_dir).replace(os.sep, "/")
            anchor = ""
            if "#" in source_target:
                english_relative = target.relative_to(DOCS.resolve()).as_posix().removeprefix(LANG + "/")
                mapped = translate_anchor(english_relative, source_target.split("#", 1)[1])
                if mapped is None:
                    continue
                anchor = "#" + mapped
            fixed = resolved + anchor
        if fixed is not None and fixed != current:
            replacements.setdefault(index, []).append((start, end, fixed))

    for index, edits in replacements.items():
        line = lines[index]
        parts, cursor = [], 0
        for start, end, fixed in sorted(edits):
            parts.append(line[cursor:start])
            parts.append(fixed)
            cursor = end
        parts.append(line[cursor:])
        lines[index] = "".join(parts)
        changed += len(edits)

    if changed and apply:
        chinese_path.write_text("\n".join(lines), encoding="utf-8")
    return changed


def main():
    global anchors, english_headings
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="report without writing")
    args = parser.parse_args()

    pairs = load_pairs()
    anchors = {relative: anchor_map(DOCS / relative, path) for relative, path in pairs.items()}
    english_headings = {
        relative: heading_slugs((DOCS / relative).read_text(encoding="utf-8")) for relative in pairs
    }

    total = 0
    for relative, path in sorted(pairs.items()):
        total += repair(relative, path, not args.check)

    missing = [
        path.relative_to(DOCS).as_posix()
        for path in DOCS.rglob("*.md")
        if path.relative_to(DOCS).parts[0] != LANG and path.relative_to(DOCS).as_posix() not in pairs
    ]
    print(f"translated pages: {len(pairs)}/{len(pairs) + len(missing)}")
    print(f"links repaired: {total}")
    if args.check:
        print(f"pending (target page not translated yet): {len(pending)}")
        for problem in problems:
            print(f"PROBLEM {problem}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
