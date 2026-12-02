# Release, CI & Dependabot Automation Guide

This guide documents the GitHub Actions workflows, Dependabot policy, Boot-aligned version scheme, and GitHub Packages publishing pipeline in `.github/`.

## 1. CI Pipeline & Required Branch Protection Gate (`.github/workflows/ci.yml`)

Every pull request to `main`, push to `main`, and release verification invokes `ci.yml` with five verification jobs aggregated into a single required status check **`ci-gate`**:

1. **`build-and-verify`**: Runs `./gradlew -p convention-plugins build check` (Gradle TestKit) followed by `./gradlew spotlessCheck test archTest contractTest jacocoTestReport jacocoTestCoverageVerification`.
2. **`integration-tests`**: Runs `./gradlew integrationTest` against real Testcontainers `2.0.5` containers and GCP emulators.
3. **`mutation-tests`**: Runs `./gradlew pitest` enforcing >= 60% mutation score.
4. **`security-and-sbom`**: Installs Trivy `v0.76.2`, runs `./gradlew cyclonedxBom trivyScan -Pspringboot.trivy.required=true`, scans the workspace filesystem for `HIGH`/`CRITICAL` CVEs (`--exit-code 1`), uploads `trivy-fs.sarif` to GitHub Code Scanning, and uploads all `**/build/reports/sbom/bom.json` artifacts.
5. **`consumer-smoke-test`**: Publishes BOM, Catalog, Convention Plugins, and core/web starters to `mavenLocal()` with a temporary CI version and runs `.github/scripts/verify-consumer-smoke.sh` on a standalone Gradle project outside the monorepo to prove single-version resolution end-to-end.
6. **`ci-gate`**: Fails unless all five upstream jobs report `success`.

### Recommended Branch Protection on `main`
- Require a pull request before merging
- Require status checks to pass before merging: select **`ci-gate`** (single check — adding/renaming internal CI jobs will never break branch protection)
- Enable **Allow auto-merge** in repository Settings -> General (required for Dependabot auto-merge)

## 2. Dependabot Grouping & Auto-Merge

### Grouped Updates (`.github/dependabot.yml`)
- **Gradle (`/` and `/convention-plugins`):** Runs weekly (Monday 04:00 UTC) with commit prefix `build(deps)` and 5 logical groups (`spring-ecosystem`, `gcp-ecosystem`, `observability-and-logging`, `testing-and-quality`, `other-minor-and-patch`) to avoid PR storms.
- **GitHub Actions (`/`):** Runs weekly with commit prefix `ci(deps)` (non-releasing commit type so CI action bumps do not cut unnecessary Maven releases).

### Auto-Merge Policy (`.github/workflows/dependabot-auto-merge.yml`)
- Runs on `pull_request_target` **strictly restricted** to `github.actor == 'dependabot[bot]'` and **never checks out PR code**.
- **Patch & Minor updates (`semver-patch`, `semver-minor`):** Automatically approves the PR and enables squash auto-merge (`gh pr merge --auto --squash`), which waits for **`ci-gate`** to pass before merging.
- **Major updates (`semver-major`):** Never auto-merged. Automatically labeled `needs-manual-review` with a comment requesting human review.

## 3. Boot-Aligned Automated Releases (`.github/workflows/release.yml`)

### Version Format
Every published release is stamped with:

```text
<spring-boot-version>.<buildNumber>.<yyyyMMdd>
```

- `<spring-boot-version>`: parsed from `spring-boot = "..."` in `gradle/libs.versions.toml` (e.g., `4.1.3`).
- `<ddMMYYYY>`: UTC date (`date -u +%d%m%Y`, e.g., `26112026`).
- `<buildNumber>`: `GITHUB_RUN_NUMBER` (with automatic tag-collision increment if an identical tag already exists on the same UTC day).
- Local development default in `gradle.properties`: `4.1.3.0.20261202-SNAPSHOT`.

Preview version calculation locally:

```bash
.github/scripts/compute-next-version.sh --dry-run
```

### Commit Filtering
- Releasable commits (`feat`, `fix`, `perf`, `refactor`, `build(deps)`, `chore(deps)`, breaking changes) trigger a release.
- Commits consisting solely of `docs:`, `ci:`, `test:`, or `style:` since the last `<spring-boot-version>.*.*` tag are skipped automatically (`should_release=false`).
- Manual `workflow_dispatch` runs with `--force` and supports optional `release_version` override and `dry_run=true`.

### Atomic Staged Publish to GitHub Packages
After re-verifying the exact candidate version via `ci.yml` (`workflow_call`), `release.yml` publishes all 18 Maven/Gradle artifacts to `https://maven.pkg.github.com/gsswain/gsswain-springboot-starters` in strict dependency order:

1. **Stage 1:** `:platform:bom:publish` (`springboot-starters-bom`)
2. **Stage 2:** `./gradlew -p convention-plugins -PreleaseVersion="${NEXT_VERSION}" publish` (embeds `NEXT_VERSION` into `META-INF/springboot-starters-version.properties`)
3. **Stage 3:** All 16 starter modules (`:starters:starter-*:publish`)
4. **Tag & Release:** Pushes annotated git tag `<NEXT_VERSION>` and creates a GitHub Release with auto-generated release notes, copy-pasteable upgrade snippet, and attached CycloneDX SBOM files.

## 4. Workflow Authentication & V2 Roadmap

- **V1 default:** `dependabot-auto-merge.yml` and `release.yml` work out of the box using the built-in `GITHUB_TOKEN` (`contents: write`, `packages: write`, `pull-requests: write`).
- **Optional GitHub App token (V2 / opt-in):** GitHub does not trigger downstream `push` workflows from merges performed by `GITHUB_TOKEN`. Both workflows already include an optional hook: if repository secrets `RELEASE_APP_ID` and `RELEASE_APP_PRIVATE_KEY` are configured, they mint a short-lived GitHub App token automatically; otherwise you can trigger `release.yml` via `workflow_dispatch` after a Dependabot auto-merge.
- **Optional consumer notifications (`repository_dispatch`):** After creating a GitHub Release, `release.yml` can notify subscribed consumer repositories instantaneously with a `starter-release` `repository_dispatch` event (payload: `version`, `spring_boot_version`, `source_repo`). To enable it:
  1. Set repository **Variable** `CONSUMER_REPOS` to a comma- or newline-separated list of `owner/repo` names (e.g., `GSSwain/custom-springboot-starter-web-redis-demo`).
  2. Set repository **Secret** `CONSUMER_DISPATCH_TOKEN` (a fine-grained PAT or GitHub App token with `Contents: write` on the subscribed consumer repos, since the default `GITHUB_TOKEN` is scoped to this repo only).
  - If unset, the step is skipped cleanly; failed dispatches log a warning without failing the release.
- **Parked for V2:** Maven Central publishing and Gradle Plugin Portal publishing.

## 5. Rollback Policy

GitHub Packages artifact versions are immutable. To roll back a faulty release:
1. Revert the offending commit on `main` (`git revert <sha>`).
2. Let `release.yml` publish a new forward release (`<spring-boot-version>.<nextBuildNumber>.<yyyyMMdd>`).
3. Consumers update their single plugin version line to the new release.
