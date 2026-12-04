#!/usr/bin/env python3
"""Convert plain-text multilingual release notes into collapsible GitHub sections."""
from pathlib import Path
import re
import sys

LANGUAGES = {
    "magyar": ("🇭🇺", "Magyar"),
    "hungarian": ("🇭🇺", "Magyar"),
    "english": ("🇬🇧", "English"),
    "angol": ("🇬🇧", "English"),
    "deutsch": ("🇩🇪", "Deutsch"),
    "german": ("🇩🇪", "Deutsch"),
    "német": ("🇩🇪", "Deutsch"),
    "русский": ("🇷🇺", "Русский"),
    "russian": ("🇷🇺", "Русский"),
    "orosz": ("🇷🇺", "Русский"),
}

LANGUAGE_RE = re.compile(
    r"^\s*(?:#{1,6}\s*)?(?:(?:🇭🇺|🇬🇧|🇩🇪|🇷🇺)\s*)?"
    r"(MAGYAR|HUNGARIAN|ENGLISH|ANGOL|DEUTSCH|GERMAN|NÉMET|РУССКИЙ|RUSSIAN|OROSZ)"
    r"\s*$",
    re.IGNORECASE,
)
EXTRA_RE = re.compile(r"^\s*(UI\s*/\s*TTS|[A-ZÁÉÍÓÖŐÚÜŰ][^:]{2,60} javítás)\b.*:?\s*$", re.IGNORECASE)


def escape_summary(value: str) -> str:
    return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def render(lines: list[str]) -> str:
    lines = [line.rstrip() for line in lines]
    while lines and not lines[0].strip():
        lines.pop(0)
    while lines and not lines[-1].strip():
        lines.pop()

    intro = []
    sections = []
    current_title = None
    current_lines = []

    def flush():
        nonlocal current_title, current_lines
        if current_title:
            body = "\n".join(current_lines).strip()
            sections.append((current_title, body))
        current_title = None
        current_lines = []

    for line in lines:
        match = LANGUAGE_RE.match(line)
        if match:
            flush()
            key = match.group(1).casefold()
            emoji, label = LANGUAGES[key]
            current_title = f"{emoji} {label}"
            continue

        if EXTRA_RE.match(line):
            flush()
            current_title = line.strip().rstrip(":")
            continue

        if current_title is None:
            intro.append(line)
        else:
            current_lines.append(line)

    flush()

    if not sections:
        body = "\n".join(lines).strip()
        if not body:
            return ""
        return (
            "<details>\n<summary><strong>Release notes</strong></summary>\n\n"
            + body + "\n\n</details>"
        )

    # A release-notes TXT may contain several update batches, each with
    # its own translations. Merge repeated language headings into one section
    # so every language appears exactly once in the rendered release body.
    merged_sections = []
    section_positions = {}
    for title, body in sections:
        if title in section_positions:
            index = section_positions[title]
            previous_title, previous_body = merged_sections[index]
            merged_body = "\n\n".join(part for part in (previous_body, body) if part)
            merged_sections[index] = (previous_title, merged_body)
        else:
            section_positions[title] = len(merged_sections)
            merged_sections.append((title, body))

    output = []
    intro_text = "\n".join(intro).strip()
    if intro_text:
        output.append(intro_text)
        output.append("")

    for title, body in merged_sections:
        output.extend(["<details>", "", f"<summary><strong>{escape_summary(title)}</strong></summary>", ""])
        if body:
            output.append(body)
            output.append("")
        output.append("</details>")
        output.append("")

    return "\n".join(output).strip() + "\n"


def main():
    if len(sys.argv) != 2:
        raise SystemExit("Usage: format_release_notes.py RELEASE_NOTES.txt")
    path = Path(sys.argv[1])
    if not path.is_file():
        raise SystemExit(f"Release notes file not found: {path}")
    path.write_text(render(path.read_text(encoding="utf-8").splitlines()), encoding="utf-8")


if __name__ == "__main__":
    main()
