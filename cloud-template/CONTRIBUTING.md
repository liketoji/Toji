# Contributing to Toji Modules

Thanks for helping expand Toji! This registry uses declarative JSON manifests and automated GitHub Actions verification so every module catalog published to GitHub Pages is tamper-evident.

## Security Policy
This registry strictly accepts **declarative JSON metadata only**. Executable binaries (`.dex`, `.jar`, `.apk`, `.so`, `.class`, `.exe`, `.sh`) are automatically rejected by CI and blocked by the Toji Android client.

## How to Submit or Update a Module
1. Fork this repository.
2. Create or edit `modules/<id>.json`. The filename stem **must** match the `"id"` field inside the file.
3. Required fields:
   ```json
   {
     "id": "standard.my_module",
     "title": "My Module",
     "description": "Short beginner-friendly explanation under 180 characters.",
     "category": "STANDARD",
     "version": "1.0.0",
     "license": "MIT",
     "repository": "https://github.com/your-username/your-repo"
   }
   ```
   - `category` must be `ACCESS`, `EDIT`, or `STANDARD`.
   - `version` must follow semver (`1.0` or `1.0.0`).
   - All URLs must start with `https://`.
4. Run the zero-dependency validator locally:
   ```bash
   python3 scripts/registry_tool.py validate
   ```
5. Open a pull request. The **Validate Module Pull Request** workflow will verify your schema, ID uniqueness, HTTPS URLs, and 512 KB catalog cap.
6. Once merged to `main`, **Build & Publish Toji Module Cloud** automatically rebuilds `toji-modules.json`, `catalog.json`, `checksums.json`, and deploys them to GitHub Pages.
