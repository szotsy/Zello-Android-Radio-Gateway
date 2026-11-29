#!/usr/bin/env python3
"""One-time migration: make every published GitHub Release body collapsible."""
from pathlib import Path
import os
import subprocess
import tempfile

from format_release_notes import render

REPO = os.environ.get("GITHUB_REPOSITORY", "szotsy/Zello-Android-Radio-Gateway")


def gh(*args: str) -> str:
    result = subprocess.run(
        ["gh", *args],
        check=True,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    return result.stdout


def main() -> None:
    tags = [
        line.strip()
        for line in gh(
            "api",
            "--paginate",
            f"repos/{REPO}/releases?per_page=100",
            "--jq",
            ".[] | select(.draft == false) | .tag_name",
        ).splitlines()
        if line.strip()
    ]

    updated = 0
    skipped = 0
    for tag in tags:
        body = gh("release", "view", tag, "--repo", REPO, "--json", "body", "--jq", ".body")
        if "<details>" in body:
            print(f"SKIP {tag}: already collapsible")
            skipped += 1
            continue

        formatted = render(body.splitlines())
        if formatted.strip() == body.strip():
            print(f"SKIP {tag}: no formatting changes")
            skipped += 1
            continue

        with tempfile.NamedTemporaryFile(
            mode="w", encoding="utf-8", suffix=".md", delete=False
        ) as handle:
            handle.write(formatted)
            notes_path = handle.name

        try:
            gh("release", "edit", tag, "--repo", REPO, "--notes-file", notes_path)
        finally:
            Path(notes_path).unlink(missing_ok=True)

        print(f"UPDATED {tag}")
        updated += 1

    print(f"Finished: {updated} updated, {skipped} skipped, {len(tags)} releases checked.")


if __name__ == "__main__":
    main()
