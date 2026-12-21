---
name: rea-apk-analysis
description: Static reverse-engineering analysis of an Android APK (REA agents with JADX + Apktool providers) for interoperability understanding. Use when studying a target APK's architecture/manifest/classes without copying its code.
---

# REA APK analysis

Static analysis of a legally-obtained target APK to understand its architecture for **clean-room interoperability**. Used for the LeviLauncher study behind `docs/levilauncher-rea-analysis.md`. **Analyze only — never copy target code/assets into KS MPL.**

## Tooling (pinned for this project)
- **REA** (`rea-agents`) with JADX MCP + Apktool providers.
- JADX headless MCP JAR: `/tmp/opencode/tools/jadx-headless-mcp-0.8.0-all.jar`.
- Apktool: `/tmp/opencode/tools/apktool` (3.0.3).
- Env: `REA_JADX_HEAP_MIB=4096`, `REA_JADX_OPERATION_TIMEOUT_MS=600000`, `REA_APKTOOL_COMMAND=/tmp/opencode/tools/apktool`.
- build-tools 36.0.0 (`aapt2 dump badging/xmltree`, `apksigner`) for manifest/badging cross-checks.

## Workflow
1. **Identify the artifact**: size, SHA-256, package name, versionName/Code, min/target/compileSdk, class count, resource count.
2. **Manifest**: decoded `AndroidManifest.xml` — components, exported surface, permissions, `<queries>`, features, native ABI.
3. **Classes**: REA class listing; focus on the target package's classes (e.g. `org.levimc.launcher.*`).
4. **Methods**: decompile key method bodies (launch pipeline, runtime prep, package manager, services). Record direct evidence vs. inference.
5. **Resources/strings**: decoded `res/values/strings.xml`, layouts, assets; count and sample.
6. **Native boundary**: list `lib/<abi>/*.so`; mark un-reversed native behavior as inferred.
7. **Dependencies**: `META-INF/*.version` records for bundled libraries.

## Evidence discipline
- Label every claim **direct** (manifest/field/method body) vs **inferred** (from references/resources/strings) vs **unknown/not-performed**.
- Do not claim signature identity unless verified; do not claim live-service/auth/license behavior unless executed.
- Keep all target APK + decoded output under `/tmp/opencode/` (never commit). Commit only the written analysis (`docs/levilauncher-rea-analysis.md`) and KS MPL's own code.

## Output
A report with: scope/legality/method, artifact identity, manifest findings, reconstructed architecture, step-by-step pipeline evidence, feature inventory, reimplementation strategy, and an evidence index. Distinguish what KS MPL will and will not reimplement (legal/security boundaries).

## Helper
`.opencode/scripts/run-replicant-mcp.sh` launches the pinned Android MCP server with the SDK on PATH (see `opencode.json`).