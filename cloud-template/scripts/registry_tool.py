#!/usr/bin/env python3
"""
Zero-dependency validator and index builder for a Toji GitHub Pages module registry.

Commands:
  python3 scripts/registry_tool.py validate   # Validate modules/*.json & block binaries
  python3 scripts/registry_tool.py build      # Validate, compile catalog, compute SHA-256 & dist/
"""

from __future__ import annotations

import hashlib
import html
import json
import re
import shutil
import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
CONFIG_PATH = ROOT / "registry.config.json"
MODULES_DIR = ROOT / "modules"
DIST_DIR = ROOT / "dist"

ALLOWED_CATEGORIES = {"ACCESS", "EDIT", "STANDARD"}
ALLOWED_TIERS = {"CORE", "UTILITY", "GOLD", "PRO", "INDUSTRY"}
TIER_RANK = {"CORE": 0, "UTILITY": 1, "GOLD": 2, "PRO": 3, "INDUSTRY": 4}
FORBIDDEN_EXTENSIONS = {
    ".dex", ".jar", ".apk", ".aab", ".so", ".dll", ".exe",
    ".class", ".bat", ".sh", ".ps1", ".wasm", ".bin"
}
ID_PATTERN = re.compile(r"^[a-z][a-z0-9_.-]{2,63}$")
VERSION_PATTERN = re.compile(r"^\d+\.\d+(\.\d+)?$")
REQUIRED_MODULE_FIELDS = ("id", "title", "description", "category", "version")
MAX_CATALOG_BYTES = 512 * 1024


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def canonical_json_bytes(obj: Any) -> bytes:
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode("utf-8")


def validate_https_url(url: str, field_name: str, source: str, errors: list[str]) -> None:
    if not isinstance(url, str) or not url.strip():
        errors.append(f"{source}: '{field_name}' must be a non-empty HTTPS URL.")
        return
    clean = url.strip()
    if not clean.startswith("https://"):
        errors.append(f"{source}: '{field_name}' must use HTTPS (got '{clean}').")


def load_config(errors: list[str]) -> dict[str, Any]:
    if not CONFIG_PATH.exists():
        errors.append("Missing registry.config.json at repository root.")
        return {}
    try:
        cfg = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        errors.append(f"registry.config.json: invalid JSON ({exc}).")
        return {}

    if not isinstance(cfg, dict):
        errors.append("registry.config.json: root must be a JSON object.")
        return {}

    for key in ("name", "author"):
        if not isinstance(cfg.get(key), str) or not cfg[key].strip():
            errors.append(f"registry.config.json: '{key}' must be a non-empty string.")

    for opt_url in ("homepage", "repository"):
        if opt_url in cfg and cfg[opt_url] not in (None, ""):
            validate_https_url(cfg[opt_url], opt_url, "registry.config.json", errors)

    return cfg


def scan_forbidden_files(errors: list[str]) -> None:
    skip_dirs = {".git", "dist"}
    for path in ROOT.rglob("*"):
        if not path.is_file():
            continue
        if any(part in skip_dirs for part in path.relative_to(ROOT).parts):
            continue
        if path.suffix.lower() in FORBIDDEN_EXTENSIONS:
            rel = path.relative_to(ROOT).as_posix()
            errors.append(
                f"Forbidden executable/binary artifact '{rel}'. "
                "Toji registries accept declarative JSON manifests only."
            )


def load_and_validate_modules(errors: list[str]) -> list[dict[str, Any]]:
    if not MODULES_DIR.exists():
        errors.append("Missing modules/ directory.")
        return []

    seen_ids: dict[str, str] = {}
    compiled: list[dict[str, Any]] = []

    json_files = sorted(MODULES_DIR.glob("*.json"))
    if not json_files:
        errors.append("modules/ contains no *.json descriptors.")
        return []

    for path in json_files:
        rel = path.relative_to(ROOT).as_posix()
        try:
            raw = json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            errors.append(f"{rel}: invalid JSON ({exc}).")
            continue

        if not isinstance(raw, dict):
            errors.append(f"{rel}: root must be a JSON object.")
            continue

        missing = [f for f in REQUIRED_MODULE_FIELDS if not isinstance(raw.get(f), str) or not raw[f].strip()]
        if missing:
            errors.append(f"{rel}: missing or blank required field(s): {', '.join(missing)}.")
            continue

        mod_id = raw["id"].strip()
        if not ID_PATTERN.match(mod_id):
            errors.append(f"{rel}: invalid module id '{mod_id}'. Use lowercase letters, digits, dots, underscores, or hyphens.")
        if path.stem != mod_id:
            errors.append(f"{rel}: filename stem '{path.stem}' must match module id '{mod_id}'.")
        if mod_id in seen_ids:
            errors.append(f"{rel}: duplicate module id '{mod_id}' (already declared in {seen_ids[mod_id]}).")
        else:
            seen_ids[mod_id] = rel

        category = raw["category"].strip().upper()
        if category not in ALLOWED_CATEGORIES:
            errors.append(f"{rel}: invalid category '{category}'. Allowed: {', '.join(sorted(ALLOWED_CATEGORIES))}.")

        version = raw["version"].strip()
        if not VERSION_PATTERN.match(version):
            errors.append(f"{rel}: invalid version '{version}'. Use semver format like 1.0 or 1.0.0.")

        title = raw["title"].strip()
        description = raw["description"].strip()
        if len(title) > 48:
            errors.append(f"{rel}: title exceeds 48 characters.")
        if len(description) > 180:
            errors.append(f"{rel}: description exceeds 180 characters.")

        entry: dict[str, Any] = {
            "id": mod_id,
            "title": title,
            "description": description,
            "category": category,
            "version": version,
        }
        raw_tier = raw.get("tier")
        if isinstance(raw_tier, str) and raw_tier.strip():
            tier_val = raw_tier.strip().upper()
            if tier_val not in ALLOWED_TIERS:
                errors.append(f"{rel}: invalid tier '{tier_val}'. Allowed: {', '.join(sorted(ALLOWED_TIERS))}.")
            else:
                entry["tier"] = tier_val
        for opt_field in ("license", "minAppVersion"):
            val = raw.get(opt_field)
            if isinstance(val, str) and val.strip():
                entry[opt_field] = val.strip()

        for opt_url in ("repository", "homepage"):
            val = raw.get(opt_url)
            if val not in (None, ""):
                validate_https_url(val, opt_url, rel, errors)
                if isinstance(val, str) and val.strip().startswith("https://"):
                    entry[opt_url] = val.strip()

        entry["entryHash"] = sha256_bytes(canonical_json_bytes(entry))
        compiled.append(entry)

    category_rank = {"ACCESS": 0, "STANDARD": 1, "EDIT": 2}
    compiled.sort(key=lambda item: (TIER_RANK.get(item.get("tier", "UTILITY"), 9), category_rank.get(item["category"], 9), item["id"]))
    return compiled


def render_index_html(catalog: dict[str, Any], catalog_sha: str) -> str:
    title = html.escape(catalog["name"])
    author = html.escape(catalog["author"])
    description = html.escape(catalog.get("description", "Declarative module catalog for Toji."))
    generated = html.escape(catalog["generatedAt"])
    short_hash = catalog_sha[:16]
    rows = []
    for mod in catalog["modules"]:
        tier_label = html.escape(mod.get("tier", "UTILITY"))
        rows.append(
            f"<tr>"
            f"<td><code>{html.escape(mod['id'])}</code></td>"
            f"<td><strong>{html.escape(mod['title'])}</strong><br><small>{html.escape(mod['description'])}</small></td>"
            f"<td><span class='tier'>{tier_label}</span></td>"
            f"<td>{html.escape(mod['category'])}</td>"
            f"<td>v{html.escape(mod['version'])}</td>"
            f"<td><code>{html.escape(mod['entryHash'][:12])}…</code></td>"
            f"</tr>"
        )
    table_rows = "\n".join(rows)
    return f"""<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>{title}</title>
  <style>
    :root {{ color-scheme: light dark; font-family: system-ui, -apple-system, sans-serif; }}
    body {{ max-width: 960px; margin: 0 auto; padding: 2rem 1rem 4rem; line-height: 1.5; }}
    .badge {{ display: inline-block; padding: 0.25rem 0.65rem; border-radius: 999px; font-size: 0.8rem; font-weight: 600; background: #2F55D422; color: #2F55D4; }}
    .tier {{ display: inline-block; padding: 0.15rem 0.45rem; border-radius: 6px; font-size: 0.72rem; font-weight: 700; background: #2F55D418; color: #2F55D4; }}
    @media (prefers-color-scheme: dark) {{ .badge, .tier {{ background: #A9BCFF22; color: #A9BCFF; }} }}
    code {{ font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.86em; }}
    .links {{ display: flex; flex-wrap: wrap; gap: 0.75rem; margin: 1.25rem 0; }}
    .links a {{ padding: 0.45rem 0.85rem; border: 1px solid #8884; border-radius: 10px; text-decoration: none; color: inherit; font-size: 0.9rem; }}
    table {{ width: 100%; border-collapse: collapse; margin-top: 1.5rem; font-size: 0.92rem; }}
    th, td {{ text-align: left; padding: 0.65rem 0.5rem; border-bottom: 1px solid #8883; vertical-align: top; }}
    small {{ opacity: 0.75; }}
  </style>
</head>
<body>
  <span class="badge">Schema v{catalog['schemaVersion']} • SHA-256 Verified</span>
  <h1>{title}</h1>
  <p>{description}</p>
  <p><small>Maintainer: {author} • Updated: {generated} • Catalog SHA-256: <code>{short_hash}…</code></small></p>
  <div class="links">
    <a href="toji-modules.json">toji-modules.json</a>
    <a href="catalog.json">catalog.json</a>
    <a href="checksums.json">checksums.json</a>
    <a href="toji-modules.json.sha256">toji-modules.json.sha256</a>
  </div>
  <table>
    <thead>
      <tr><th>ID</th><th>Module</th><th>Tier</th><th>Category</th><th>Version</th><th>Hash</th></tr>
    </thead>
    <tbody>
      {table_rows}
    </tbody>
  </table>
</body>
</html>
"""


def run_validate() -> tuple[dict[str, Any], list[dict[str, Any]]]:
    errors: list[str] = []
    scan_forbidden_files(errors)
    config = load_config(errors)
    modules = load_and_validate_modules(errors)
    if errors:
        print("Validation failed:", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        sys.exit(1)
    print(f"Validation passed: {len(modules)} module descriptor(s), 0 binary artifacts.")
    return config, modules


def run_build() -> None:
    config, modules = run_validate()
    generated_at = datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")

    catalog: dict[str, Any] = {
        "schemaVersion": int(config.get("schemaVersion", 2)),
        "name": config["name"].strip(),
        "author": config["author"].strip(),
        "description": str(config.get("description", "")).strip(),
        "generatedAt": generated_at,
        "modules": modules,
    }
    for opt in ("homepage", "repository"):
        if config.get(opt):
            catalog[opt] = config[opt].strip()

    catalog_bytes = (json.dumps(catalog, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
    if len(catalog_bytes) > MAX_CATALOG_BYTES:
        print(
            f"Build failed: compiled catalog ({len(catalog_bytes)} bytes) exceeds Toji's 512 KB limit.",
            file=sys.stderr,
        )
        sys.exit(1)

    catalog_sha = sha256_bytes(catalog_bytes)

    checksums = {
        "schemaVersion": 2,
        "algorithm": "SHA-256",
        "generatedAt": generated_at,
        "files": {
            "toji-modules.json": catalog_sha,
            "catalog.json": catalog_sha,
        },
        "modules": {m["id"]: m["entryHash"] for m in modules},
    }
    checksums_bytes = (json.dumps(checksums, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
    sha_line = f"{catalog_sha}  toji-modules.json\n".encode("utf-8")
    catalog_sha_line = f"{catalog_sha}  catalog.json\n".encode("utf-8")

    # Write root files (so raw.githubusercontent.com works out of the box)
    (ROOT / "toji-modules.json").write_bytes(catalog_bytes)
    (ROOT / "catalog.json").write_bytes(catalog_bytes)
    (ROOT / "checksums.json").write_bytes(checksums_bytes)
    (ROOT / "toji-modules.json.sha256").write_bytes(sha_line)
    (ROOT / "catalog.json.sha256").write_bytes(catalog_sha_line)

    # Write dist/ directory for GitHub Pages deployment
    if DIST_DIR.exists():
        shutil.rmtree(DIST_DIR)
    DIST_DIR.mkdir(parents=True, exist_ok=True)
    (DIST_DIR / "toji-modules.json").write_bytes(catalog_bytes)
    (DIST_DIR / "catalog.json").write_bytes(catalog_bytes)
    (DIST_DIR / "checksums.json").write_bytes(checksums_bytes)
    (DIST_DIR / "toji-modules.json.sha256").write_bytes(sha_line)
    (DIST_DIR / "catalog.json.sha256").write_bytes(catalog_sha_line)
    (DIST_DIR / "index.html").write_text(render_index_html(catalog, catalog_sha), encoding="utf-8")
    shutil.copytree(MODULES_DIR, DIST_DIR / "modules")

    print(f"Built catalog with {len(modules)} modules ({len(catalog_bytes)} bytes).")
    print(f"SHA-256: {catalog_sha}")


def main() -> None:
    cmd = sys.argv[1] if len(sys.argv) > 1 else "validate"
    if cmd == "validate":
        run_validate()
    elif cmd == "build":
        run_build()
    else:
        print(f"Unknown command: {cmd}. Use 'validate' or 'build'.", file=sys.stderr)
        sys.exit(2)


if __name__ == "__main__":
    main()
