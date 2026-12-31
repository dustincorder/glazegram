#!/usr/bin/env python3
import asyncio
import os
import re
import subprocess
import sys
from pathlib import Path

_loop = asyncio.new_event_loop()
asyncio.set_event_loop(_loop)

from pyrogram import Client
from pyrogram.enums import MessageEntityType
from pyrogram.types import MessageEntity


def utf16_len(s: str) -> int:
    return len(s.encode("utf-16-le")) // 2


class RichText:
    def __init__(self) -> None:
        self.parts: list[str] = []
        self.entities: list[MessageEntity] = []
        self.offset = 0

    def add(self, text: str, entity_type: MessageEntityType | None = None, url: str | None = None) -> "RichText":
        if not text:
            return self
        length = utf16_len(text)
        if entity_type is not None:
            kwargs = {"type": entity_type, "offset": self.offset, "length": length}
            if url:
                kwargs["url"] = url
            self.entities.append(MessageEntity(**kwargs))
        self.parts.append(text)
        self.offset += length
        return self

    def build(self) -> tuple[str, list[MessageEntity]]:
        return "".join(self.parts), self.entities


def get_prop(path: Path, key: str, default: str = "") -> str:
    if not path.exists():
        return default
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith(key + "="):
            return line.split("=", 1)[1].strip()
    return default


def get_changelog(max_items: int = 20) -> list[str]:
    try:
        out = subprocess.check_output(
            ["git", "log", f"-n{max_items}", "--no-merges", "--pretty=format:%s"],
            text=True,
            stderr=subprocess.DEVNULL,
        )
        lines = []
        for raw in out.splitlines():
            msg = raw.strip()
            if msg:
                lines.append(f"• {msg}")
        return lines
    except Exception:
        return []


def build_caption(
    version_name: str,
    version_code: str,
    build_number: str,
    short_sha: str,
    abi: str,
    repo: str,
    run_id: str,
    tag: str,
    changelog: list[str],
) -> tuple[str, list[MessageEntity]]:
    rt = RichText()
    rt.add(f"Glazegram · build #{build_number}", MessageEntityType.BOLD).add("\n")
    rt.add(f"#{tag}", MessageEntityType.HASHTAG)
    rt.add(f"  ·  v{version_name} ({version_code})  ·  ")
    rt.add(short_sha, MessageEntityType.CODE)
    rt.add(f"  ·  {abi}\n")

    if changelog:
        rt.add("\n")
        block = "Changelog\n" + "\n".join(changelog)
        bq_type = getattr(MessageEntityType, "EXPANDABLE_BLOCKQUOTE", getattr(MessageEntityType, "BLOCKQUOTE", None))
        rt.add(block, bq_type)
        rt.add("\n")

    if repo and short_sha:
        rt.add("\n")
        rt.add("Commit", MessageEntityType.TEXT_LINK, url=f"https://github.com/{repo}/commit/{short_sha}")
        if run_id:
            rt.add("  ·  ")
            rt.add("Actions run", MessageEntityType.TEXT_LINK, url=f"https://github.com/{repo}/actions/runs/{run_id}")

    text, entities = rt.build()
    # Telegram caption limit is 1024 UTF-16 code units; trim gracefully if needed.
    if utf16_len(text) > 1024:
        return build_caption(
            version_name, version_code, build_number, short_sha, abi, repo, run_id, tag, changelog[:5]
        ) if len(changelog) > 5 else (text[:990], [e for e in entities if e.offset + e.length <= 990])
    return text, entities


async def main() -> None:
    apk_path = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    if not apk_path or not apk_path.exists():
        print(f"APK not found: {apk_path}", file=sys.stderr)
        sys.exit(1)

    api_id = int(os.environ["TELEGRAM_APP_ID"])
    api_hash = os.environ["TELEGRAM_APP_HASH"]
    session = os.environ["PYROGRAM_SESSION_STRING"]
    target_raw = os.environ.get("TELEGRAM_TARGET_CI") or os.environ.get("TELEGRAM_TARGET_DEV") or ""
    if not target_raw:
        print("No target chat configured, skipping publish.")
        return
    target: int | str = int(target_raw) if re.fullmatch(r"-?\d+", target_raw) else target_raw

    props = Path("gradle.properties")
    version_name = get_prop(props, "APP_VERSION_NAME", "0.0.0")
    version_code = get_prop(props, "APP_VERSION_CODE", "0")
    build_number = os.environ.get("GITHUB_RUN_NUMBER", "0")
    full_sha = os.environ.get("GITHUB_SHA", "")
    short_sha = full_sha[:8] if full_sha else "local"
    abi = os.environ.get("ABI_FILTERS", "arm64-v8a")
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    run_id = os.environ.get("GITHUB_RUN_ID", "")
    tag = os.environ.get("RELEASE_TAG", "release")

    clean_name = f"glazegram-{version_name}-{short_sha}-{build_number}-{abi.replace(',', '+')}.apk"
    send_path = apk_path.parent / clean_name
    if send_path != apk_path:
        apk_path.rename(send_path)

    changelog = get_changelog(max_items=15)
    caption, entities = build_caption(
        version_name=version_name,
        version_code=version_code,
        build_number=build_number,
        short_sha=short_sha,
        abi=abi,
        repo=repo,
        run_id=run_id,
        tag=tag,
        changelog=changelog,
    )

    last_err: Exception | None = None
    for attempt in range(1, 4):
        try:
            async with Client(
                name=f"glazegram_ci_{attempt}",
                api_id=api_id,
                api_hash=api_hash,
                session_string=session,
                in_memory=True,
            ) as app:
                await app.send_document(
                    chat_id=target,
                    document=str(send_path),
                    file_name=clean_name,
                    caption=caption,
                    caption_entities=entities,
                    disable_notification=False,
                )
            print(f"Published {clean_name} to {target}")
            return
        except Exception as exc:
            last_err = exc
            print(f"Upload attempt {attempt}/3 failed: {type(exc).__name__}: {exc}", file=sys.stderr)
            if attempt < 3:
                await asyncio.sleep(5 * attempt)
    if last_err is not None:
        raise last_err


if __name__ == "__main__":
    _loop.run_until_complete(main())
