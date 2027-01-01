#!/usr/bin/env python3
"""
Deterministic generator & validator for Pangyi Android's static OTA release feed
(`android-release.json`), matching both AppUpdateChecker.kt and pangyi-ios's
docs/site/android-release.json schema.

Zero external dependencies (Python 3 stdlib only).
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import pathlib
import re
import sys
import tempfile

REPO_ROOT = pathlib.Path(__file__).resolve().parent.parent
DEFAULT_GRADLE_PATH = REPO_ROOT / "app" / "build.gradle.kts"
DEFAULT_REPO_SLUG = "russianhub/pangyi-android"
DEFAULT_APK_FILENAME = "Pangyi-Android-Flagship.apk"

SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
SEMVER_PREFIX_RE = re.compile(r"^(\d+\.\d+\.\d+)")


def parse_gradle_version(gradle_text: str) -> tuple[int, str, str]:
    """Extract (versionCode, rawVersionName, normalizedSemver) from app/build.gradle.kts."""
    code_match = re.search(r"\bversionCode\s*=\s*(\d+)", gradle_text)
    name_match = re.search(r'\bversionName\s*=\s*"([^"]+)"', gradle_text)
    if not code_match or not name_match:
        raise ValueError("Unable to parse versionCode and versionName from app/build.gradle.kts")
    version_code = int(code_match.group(1))
    raw_name = name_match.group(1).strip()
    semver_match = SEMVER_PREFIX_RE.match(raw_name)
    if not semver_match:
        raise ValueError(f"versionName '{raw_name}' does not begin with X.Y.Z semver")
    return version_code, raw_name, semver_match.group(1)


def parse_sha256_file(sha_text: str) -> str:
    """Extract and validate a 64-character lowercase hex SHA-256 digest."""
    first_token = sha_text.strip().split()[0].lower() if sha_text.strip() else ""
    if not SHA256_RE.match(first_token):
        raise ValueError(f"Invalid SHA-256 digest: '{first_token}'")
    return first_token


def build_release_feed(
    *,
    version_code: int,
    version_name: str,
    sha256: str,
    tag: str | None = None,
    published_at: str | None = None,
    repo_slug: str = DEFAULT_REPO_SLUG,
    apk_filename: str = DEFAULT_APK_FILENAME,
    highlights_zh: list[str] | None = None,
    highlights_ru: list[str] | None = None,
) -> dict:
    if version_code <= 0:
        raise ValueError(f"versionCode must be positive (got {version_code})")
    if not SEMVER_PREFIX_RE.match(version_name):
        raise ValueError(f"versionName must be semver (got '{version_name}')")
    normalized_sha = parse_sha256_file(sha256)

    resolved_tag = tag.strip() if tag else f"v{version_name}"
    if resolved_tag.startswith("refs/tags/"):
        resolved_tag = resolved_tag[len("refs/tags/") :]
    expected_tag = f"v{version_name}"
    if resolved_tag != expected_tag:
        raise ValueError(
            f"Release tag '{resolved_tag}' does not match gradle versionName '{version_name}' (expected '{expected_tag}')"
        )

    ts = published_at or dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    zh = [s.strip() for s in (highlights_zh or []) if s.strip()] or [
        f"旁译俄语 Android 官方旗舰版 v{version_name}（Build {version_code}）",
        "内置 21 万俄汉 + 9.8 万汉俄全离线 SQLite 词库与离线六格变格/变位引擎",
        "支持官方兑换码智能粘贴激活与 iOS ⇄ Android 跨端 Pro 权益互通",
    ]
    ru = [s.strip() for s in (highlights_ru or []) if s.strip()] or [
        f"Официальная сборка Pangyi Android v{version_name} (Build {version_code})",
        "Полный офлайн-словарь 210K/98K и офлайн-таблицы склонений/спряжений",
        "Умная вставка кода активации и синхронизация Pro между iOS и Android",
    ]

    return {
        "versionCode": version_code,
        "versionName": version_name,
        "publishedAt": ts,
        "downloadUrl": f"https://github.com/{repo_slug}/releases/latest/download/{apk_filename}",
        "releasePageUrl": f"https://github.com/{repo_slug}/releases/tag/{resolved_tag}",
        "sha256": normalized_sha,
        "highlightsZh": zh,
        "highlightsRu": ru,
    }


def run_self_tests() -> None:
    sample_gradle = 'versionCode = 29\nversionName = "3.9.2-pro-flagship"\n'
    vc, raw_vn, semver = parse_gradle_version(sample_gradle)
    assert vc == 29 and raw_vn == "3.9.2-pro-flagship" and semver == "3.9.2"

    sample_sha = "2868AA85C94DFDCFC8B71128E05B1FAC1212E82DEDA81F907F5F9B9649415504  Pangyi-Android-Flagship.apk\n"
    feed = build_release_feed(
        version_code=vc,
        version_name=semver,
        sha256=sample_sha,
        tag="refs/tags/v3.9.2",
        published_at="2026-12-24T07:20:00Z",
    )
    assert feed["versionCode"] == 29
    assert feed["versionName"] == "3.9.2"
    assert feed["releasePageUrl"] == "https://github.com/russianhub/pangyi-android/releases/tag/v3.9.2"
    assert feed["sha256"] == "2868aa85c94dfdcfc8b71128e05b1fac1212e82deda81f907f5f9b9649415504"

    # Mismatched tag must raise ValueError
    try:
        build_release_feed(version_code=29, version_name="3.9.2", sha256=sample_sha, tag="v3.9.9")
        raise AssertionError("Expected mismatch error for wrong tag")
    except ValueError:
        pass

    # Invalid SHA must raise ValueError
    try:
        parse_sha256_file("deadbeef  Pangyi.apk")
        raise AssertionError("Expected invalid SHA-256 error")
    except ValueError:
        pass

    # Real app/build.gradle.kts must parse cleanly when present
    if DEFAULT_GRADLE_PATH.exists():
        real_vc, _, real_semver = parse_gradle_version(DEFAULT_GRADLE_PATH.read_text(encoding="utf-8"))
        assert real_vc >= 29
        with tempfile.TemporaryDirectory() as tmpdir:
            out_path = pathlib.Path(tmpdir) / "android-release.json"
            real_feed = build_release_feed(
                version_code=real_vc,
                version_name=real_semver,
                sha256="0" * 64,
                tag=f"v{real_semver}",
            )
            out_path.write_text(json.dumps(real_feed, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            reloaded = json.loads(out_path.read_text(encoding="utf-8"))
            assert reloaded["versionCode"] == real_vc

    print("generate_release_feed.py --self-test passed (5/5 assertions)")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate Pangyi Android static OTA release feed JSON")
    parser.add_argument("--self-test", action="store_true", help="Run built-in unit tests and exit")
    parser.add_argument("--gradle", type=pathlib.Path, default=DEFAULT_GRADLE_PATH)
    parser.add_argument("--sha256-file", type=pathlib.Path, help="Path to sha256sum output file")
    parser.add_argument("--sha256", type=str, help="Raw 64-char hex SHA-256 digest")
    parser.add_argument("--tag", type=str, default=None, help="Git tag (e.g. v3.9.2 or refs/tags/v3.9.2)")
    parser.add_argument("--published-at", type=str, default=None)
    parser.add_argument("--highlight-zh", action="append", default=[])
    parser.add_argument("--highlight-ru", action="append", default=[])
    parser.add_argument("--output", type=pathlib.Path, default=pathlib.Path("android-release.json"))
    args = parser.parse_args(argv)

    if args.self_test:
        run_self_tests()
        return 0

    gradle_text = args.gradle.read_text(encoding="utf-8")
    version_code, _, semver = parse_gradle_version(gradle_text)

    if args.sha256_file:
        sha_raw = args.sha256_file.read_text(encoding="utf-8")
    elif args.sha256:
        sha_raw = args.sha256
    else:
        parser.error("Either --sha256-file or --sha256 is required")

    feed = build_release_feed(
        version_code=version_code,
        version_name=semver,
        sha256=sha_raw,
        tag=args.tag,
        published_at=args.published_at,
        highlights_zh=args.highlight_zh,
        highlights_ru=args.highlight_ru,
    )
    rendered = json.dumps(feed, ensure_ascii=False, indent=2) + "\n"
    args.output.write_text(rendered, encoding="utf-8")
    print(f"Wrote validated OTA feed to {args.output} (v{semver}, Build {version_code})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
