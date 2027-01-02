#!/usr/bin/env python3
"""Generate factual multilingual release notes from the commits in a release range."""

from __future__ import annotations

import argparse
import html
import subprocess
from pathlib import Path


LANGUAGES = (
    (
        "MAGYAR",
        "**Változások az előző kiadás óta**",
        "Az alábbi lista az ebbe a verzióba ténylegesen bekerült módosításokat mutatja. "
        "A commitcímek eredeti megfogalmazásban maradnak, hogy a műszaki tartalom ne torzuljon.",
        "Az előző kiadás óta nem történt külön felhasználói funkciót érintő módosítás.",
    ),
    (
        "ANGOL",
        "**Changes since the previous release**",
        "The list below contains changes actually included in this version. "
        "Commit titles are kept in their original wording to avoid distorting technical details.",
        "No user-facing changes were detected since the previous release.",
    ),
    (
        "DEUTSCH",
        "**Änderungen seit der vorherigen Version**",
        "Die folgende Liste enthält die tatsächlich in dieser Version enthaltenen Änderungen. "
        "Commit-Titel bleiben im Original, damit technische Details nicht verfälscht werden.",
        "Seit der vorherigen Version wurden keine direkten Änderungen für Benutzer erkannt.",
    ),
    (
        "РУССКИЙ",
        "**Изменения со времени предыдущего выпуска**",
        "Ниже перечислены изменения, фактически включённые в эту версию. "
        "Названия коммитов сохранены в оригинале, чтобы не искажать технический смысл.",
        "После предыдущего выпуска изменений, непосредственно затрагивающих пользователей, не обнаружено.",
    ),
)

# Changes limited to release automation/version bookkeeping are not app release notes.
INTERNAL_ONLY_FILES = {
    "app/src/main/java/com/videotourzala/zellogateway/AppVersion.java",
    "scripts/format_release_notes.py",
    "scripts/generate_release_notes.py",
}


def git(*args: str) -> str:
    result = subprocess.run(
        ["git", *args],
        check=True,
        text=True,
        encoding="utf-8",
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    return result.stdout


def is_user_facing(sha: str) -> bool:
    changed = [
        item for item in git(
            "diff-tree", "--no-commit-id", "--name-only", "-r", sha
        ).splitlines() if item.strip()
    ]
    if not changed:
        return True
    return not all(
        path in INTERNAL_ONLY_FILES or path.startswith(".github/workflows/")
        for path in changed
    )


def collect_commits(start_ref: str, end_ref: str) -> list[tuple[str, str]]:
    raw = git(
        "log",
        "--no-merges",
        "--reverse",
        "--format=%H%x1f%s",
        f"{start_ref}..{end_ref}",
    )
    commits: list[tuple[str, str]] = []
    for line in raw.splitlines():
        if "\x1f" not in line:
            continue
        sha, subject = line.split("\x1f", 1)
        subject = subject.strip()
        if subject and is_user_facing(sha):
            commits.append((sha, subject))
    return commits


def render(repository: str, commits: list[tuple[str, str]]) -> str:
    base_url = f"https://github.com/{repository}/commit"
    bullets = []
    for sha, subject in commits:
        # Keep the original commit title verbatim (apart from HTML-safe escaping).
        safe_subject = (
            html.escape(subject, quote=False)
            .replace("[", chr(92) + "[")
            .replace("]", chr(92) + "]")
        )
        bullets.append(f"- [{safe_subject}]({base_url}/{sha}) (`{sha[:7]}`)")

    sections = []
    for heading, title, intro, empty_message in LANGUAGES:
        lines = [heading, title, intro]
        if bullets:
            lines.extend(["", *bullets])
        else:
            lines.extend(["", empty_message])
        sections.append("\n".join(lines))
    return "\n\n".join(sections) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Generate four-language release notes from a Git commit range."
    )
    parser.add_argument("--from-ref", required=True, help="Previous release tag")
    parser.add_argument("--to-ref", required=True, help="Exact source commit")
    parser.add_argument("--repository", required=True, help="owner/repository")
    parser.add_argument("--output", required=True, help="Output TXT file")
    args = parser.parse_args()

    if "/" not in args.repository or args.repository.startswith("/") or args.repository.endswith("/"):
        raise SystemExit("Repository must use owner/repository format.")

    # Refuse to generate notes from an unrelated or incomplete history.
    git("merge-base", "--is-ancestor", args.from_ref, args.to_ref)
    commits = collect_commits(args.from_ref, args.to_ref)
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(render(args.repository, commits), encoding="utf-8")
    print(
        f"Generated four-language notes from {len(commits)} user-facing commits "
        f"({args.from_ref}..{args.to_ref})."
    )


if __name__ == "__main__":
    main()
