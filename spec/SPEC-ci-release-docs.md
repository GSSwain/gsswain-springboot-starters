# Spec: CI/CD, Automated Dependabot Release Pipeline, and Documentation — V1

## Objective

Establish automated quality enforcement, vulnerability scanning, dependency maintenance, Spring Boot-aligned automated release publishing to GitHub Packages, and complete documentation for the `gsswain/gsswain-springboot-starters` public monorepo:

1. **Comprehensive CI Pipeline (`.github/workflows/ci.yml`):** Gate every pull request and `main` commit on formatting (Spotless), unit tests, ArchUnit rules, Pact contract tests, Testcontainers 2.0.5 integration tests, JaCoCo coverage (>=80% line / >=70% branch), PITest mutation testing (>=60% score), CycloneDX SBOM + Trivy vulnerability scanning, and an isolated single-version consumer smoke test.
2. **Automated Dependency Hygiene (`.github/dependabot.yml` + `.github/workflows/dependabot-auto-merge.yml`):** Group Gradle and GitHub Actions updates via Dependabot, and automatically approve & enable auto-merge for eligible patch/minor Dependabot PRs once **all** CI gates pass (holding major bumps for human review).
3. **Automated Boot-Aligned Release & GitHub Packages Publishing (`.github/workflows/release.yml`):** Stamp every published release using the exact format `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>` (e.g., `spring-bootV4.1.3_26112026_1`), where `<spring-boot-version>` is read from `gradle/libs.versions.toml`, `<ddMMYYYY>` is UTC date (`date -u +%d%m%Y`), and `<buildNumber>` is `GITHUB_RUN_NUMBER` (or next incremented build number). Tag the release, publish the BOM, Gradle Version Catalog, Convention Plugins, and all 16 starters (`8` runtime + `8` `*-test`) to GitHub Packages (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`), and publish GitHub Release notes with attached CycloneDX SBOMs.
4. **Complete Documentation Suite:** Provide clear, copy-pasteable onboarding, architecture, testing, release, and per-starter documentation so external teams can adopt the platform in under 5 minutes.

---

## Tech Stack

| Component | Technology / Version | Purpose |
|---|---|---|
| CI/CD Runtime | GitHub Actions (`ubuntu-latest`, Docker pre-installed for Testcontainers 2.0.5) | PR verification, auto-merge, semantic release, publishing |
| JDK & Build | Temurin Java 25 LTS (`actions/setup-java@v4`), Gradle `9.9.2` (`gradle/actions/setup-gradle@v4`) | Deterministic builds & Gradle build/configuration cache |
| Formatting | Spotless `8.12.0` (`spotlessCheck`) | Enforces Google Java Format across Java & Kotlin DSL |
| Testing & Quality | JUnit 6, Testcontainers `2.0.5`, Pact JVM `4.7.7`, ArchUnit `1.5.0` (`archunit-junit6`), JaCoCo `0.8.16`, PITest `1.19.0` / `1.30.2` / `pitest-junit5-plugin` `1.2.3` | Multi-tier quality gates enforced via `ci-gate` |
| Security & SBOM | CycloneDX Gradle plugin `3.6.1` (`org.cyclonedx.bom`) + Trivy `v0.76.2` (`aquasecurity/trivy-action`) | Dependency SBOM generation, CVE scanning (`HIGH`/`CRITICAL` fail gate), GitHub Code Scanning SARIF upload |
| Dependency Automation | GitHub Dependabot v2 + `dependabot/fetch-metadata@v2` + `gh pr review` / `gh pr merge --auto --squash` | Grouped dependency PRs + safe auto-merge for patch/minor |
| Artifact Registry | GitHub Packages Maven Registry (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`) | Public Maven/Gradle hosting for BOM, catalog, convention plugins, and starters |
| Release Automation | Shell / POSIX version calculator (`.github/scripts/compute-next-version.sh`) + `gh release create` | `spring-bootV<boot>_<ddMMYYYY>_<buildNumber>` version generation, tagging, GitHub Releases, SBOM attachment |
| Workflow Auth | Default `GITHUB_TOKEN` (optional `RELEASE_APP_ID` + `RELEASE_APP_PRIVATE_KEY` if configured later) | Least-privilege repo/package publishing; GitHub App setup & downstream repo propagation parked for V2 |

---

## Commands

Run from monorepo root `/Users/gsswain/ai-code/code/spring-boot-starters`:

```bash
# Run full local CI equivalent (matches ci.yml gates via qualityCheck + mandatory Trivy)
./gradlew qualityCheck -Pspringboot.trivy.required=true

# Run individual quality & security tasks locally
./gradlew spotlessCheck test archTest contractTest integrationTest jacocoTestCoverageVerification pitest cyclonedxBom trivyScan -Pspringboot.trivy.required=true

# Run Trivy filesystem & SBOM vulnerability scan locally (requires trivy v0.76.2)
trivy fs --scanners vuln,misconfig --severity HIGH,CRITICAL --exit-code 1 .
trivy sbom --severity HIGH,CRITICAL --exit-code 1 build/reports/sbom/bom.json

# Dry-run publishing all artifacts to local Maven repo with a Boot-aligned version
./gradlew -PreleaseVersion=spring-bootV4.1.3_26112026_1 \
  :platform:bom:publishToMavenLocal \
  :platform:catalog:publishToMavenLocal \
  :convention-plugins:publishToMavenLocal \
  publishToMavenLocal

# Test Boot-aligned version calculator locally
.github/scripts/compute-next-version.sh --dry-run

# Validate GitHub Actions workflows & YAML syntax locally (when tools installed)
actionlint
yamllint .github/dependabot.yml .github/workflows/

# Publish to GitHub Packages (CI-only; requires GITHUB_ACTOR and GITHUB_TOKEN)
./gradlew -PreleaseVersion="${NEXT_VERSION}" \
  :platform:bom:publish \
  :platform:catalog:publish \
  :convention-plugins:publish \
  publish
```

---

## Project Structure

```text
.
├── .github/
│   ├── dependabot.yml                          # Grouped Gradle & GitHub Actions update schedules
│   ├── scripts/
│   │   ├── compute-next-version.sh             # Generates `spring-bootV<boot>_<ddMMYYYY>_<buildNumber>` from libs.versions.toml + UTC date + build number
│   │   └── verify-consumer-smoke.sh            # Isolated external consumer build verifying single-version UX
│   └── workflows/
│       ├── ci.yml                              # Reusable + PR/push CI workflow with single `ci-gate` aggregator
│       ├── dependabot-auto-merge.yml           # Auto-approve & enable squash auto-merge for patch/minor Dependabot PRs
│       └── release.yml                         # Auto Boot-aligned version bump, tag, staged GitHub Packages publish, GitHub Release
├── README.md                                   # Monorepo overview, 3-line quickstart, compatibility matrix, module table
├── docs/
│   ├── architecture.md                         # Boot 4 modular starters, BOM+plugin single-version design, HTTP/2, Protobuf, OTel
│   ├── consumer-guide.md                       # GitHub Packages auth, single-version setup, starter recipes, gsswain.* properties
│   ├── testing-and-quality.md                  # Test suites, Testcontainers 2.0.5, Pact 4.7.7, ArchUnit 1.5.0, PITest, JaCoCo, Spotless
│   └── release-and-dependabot.md               # Dependabot policy, branch protection, GitHub App secret setup, manual release/rollback
├── platform/
│   ├── bom/README.md                           # Managed dependency inventory & import notes
│   └── catalog/README.md                       # Gradle Version Catalog usage
├── convention-plugins/README.md                # Plugin IDs, extension DSL, quality gates
└── starters/
    ├── starter-core/README.md                  # Per-starter docs (uniform template across all 8 runtime + 8 test starters)
    ├── starter-core-test/README.md
    ├── starter-web/README.md
    ├── starter-web-test/README.md
    ├── starter-webflux/README.md
    ├── starter-webflux-test/README.md
    ├── starter-webclient/README.md
    ├── starter-webclient-test/README.md
    ├── starter-pubsub/README.md
    ├── starter-pubsub-test/README.md
    ├── starter-spanner/README.md
    ├── starter-spanner-test/README.md
    ├── starter-postgres/README.md
    ├── starter-postgres-test/README.md
    ├── starter-redis/README.md
    └── starter-redis-test/README.md
```

---

## Code Style

All GitHub Actions workflows follow least-privilege `permissions:`, explicit `concurrency:` groups, pinned major/SHA action versions, no unescaped `${{ github.event.* }}` interpolation inside `run:` blocks (always pass via `env:`), and strict separation of untrusted PR code from privileged tokens.

### Dependabot Auto-Merge Workflow Snippet (`.github/workflows/dependabot-auto-merge.yml`)

```yaml
name: Dependabot Auto-Merge

on:
  pull_request_target:
    types: [opened, reopened, synchronize]

permissions:
  pull-requests: write
  contents: write

jobs:
  auto-merge:
    if: github.actor == 'dependabot[bot]'
    runs-on: ubuntu-latest
    steps:
      - name: Fetch Dependabot metadata
        id: metadata
        uses: dependabot/fetch-metadata@v2
        with:
          github-token: ${{ secrets.GITHUB_TOKEN }}

      - name: Label major updates for manual review
        if: steps.metadata.outputs.update-type == 'version-update:semver-major'
        env:
          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          PR_URL: ${{ github.event.pull_request.html_url }}
        run: |
          gh pr edit "$PR_URL" --add-label "needs-manual-review"
          gh pr comment "$PR_URL" --body "Major dependency update detected. Auto-merge is skipped; please review breaking changes and merge manually."

      - name: Generate optional GitHub App token (when configured)
        if: steps.metadata.outputs.update-type != 'version-update:semver-major' && secrets.RELEASE_APP_ID != '' && secrets.RELEASE_APP_PRIVATE_KEY != ''
        id: app-token
        uses: actions/create-github-app-token@v1
        with:
          app-id: ${{ secrets.RELEASE_APP_ID }}
          private-key: ${{ secrets.RELEASE_APP_PRIVATE_KEY }}

      - name: Approve and enable auto-merge (waits for required ci-gate check)
        if: steps.metadata.outputs.update-type != 'version-update:semver-major'
        env:
          GH_TOKEN: ${{ steps.app-token.outputs.token || secrets.GITHUB_TOKEN }}
          PR_URL: ${{ github.event.pull_request.html_url }}
        run: |
          gh pr review --approve "$PR_URL"
          gh pr merge --auto --squash "$PR_URL"
```

### CI Gate & Publishing Order Specification

#### 1. `.github/workflows/ci.yml` Jobs & Required Gate
- **Triggers:** `pull_request` (to `main`), `push` (to `main`), `workflow_call` (reused by `release.yml`), `workflow_dispatch`.
- **Job Graph:**
  1. `build-and-verify`: JDK 25 + Gradle cache -> `./gradlew spotlessCheck test archTest contractTest jacocoTestCoverageVerification`. Uploads JUnit XML & JaCoCo HTML reports.
  2. `integration-tests` (`needs: build-and-verify`): Runs `./gradlew integrationTest` with Testcontainers 2.0.5 (Postgres, Redis, Pub/Sub emulator, Spanner emulator, WireMock). Uploads Testcontainers test reports on failure.
  3. `mutation-tests` (`needs: build-and-verify`): Runs `./gradlew pitest` enforcing >= 60% mutation score across starters and sample apps. Uploads PITest HTML/XML reports.
  4. `security-and-sbom` (`needs: build-and-verify`): Runs `./gradlew cyclonedxBom trivyScan -Pspringboot.trivy.required=true` -> scans repo & generated CycloneDX SBOMs with Trivy `v0.76.2` (`--severity HIGH,CRITICAL --exit-code 1`) -> uploads SARIF to GitHub Code Scanning and SBOM artifacts.
  5. `consumer-smoke-test` (`needs: build-and-verify`): Publishes BOM, catalog, convention-plugins, and starters to `mavenLocal()` with `-PreleaseVersion=spring-bootV4.1.3_26112026_0-ci` and runs `.github/scripts/verify-consumer-smoke.sh` (an external standalone Gradle project applying `id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_0-ci"` with zero versions on starters) to prove single-version resolution end-to-end.
  6. `ci-gate` (`needs: [build-and-verify, integration-tests, mutation-tests, security-and-sbom, consumer-smoke-test]`, `if: always()`): Fails if any upstream job result is not `success`. Configured as the **sole required status check** in GitHub branch protection so adding/renaming internal CI jobs never breaks branch protection or Dependabot auto-merge.

#### 2. `.github/dependabot.yml` Grouping Policy
- `gradle` ecosystem:
  - Directories: `/`, `/convention-plugins` (covering `gradle/libs.versions.toml`, BOM, starters, plugins, and samples).
  - Schedule: `weekly` (Monday 04:00 UTC) for routine updates; GitHub security updates remain immediate.
  - Commit message prefix: `build(deps)` (ensures `release.yml` recognizes dependency updates as releasable and generates `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>`).
  - Groups:
    - `spring-ecosystem`: `org.springframework.*`
    - `gcp-ecosystem`: `com.google.cloud:*`, `com.google.protobuf:*`, `io.grpc:*`
    - `observability-and-logging`: `io.micrometer:*`, `io.opentelemetry:*`, `net.logstash.logback:*`
    - `testing-and-quality`: `org.testcontainers:*`, `au.com.dius.pact*`, `com.tngtech.archunit:*`, `org.pitest:*`, `info.solidsoft.*`, `com.diffplug.spotless:*`, `org.jacoco:*`
    - `other-minor-and-patch`: all remaining `minor`/`patch` updates grouped together to avoid PR storms.
- `github-actions` ecosystem:
  - Schedule: `weekly`, grouped under `github-actions`, commit prefix `ci(deps)` (non-releasing `ci:` commit so action bumps do not cut unnecessary Maven releases).

#### 3. `.github/workflows/release.yml` Triggers, Boot-Aligned Versioning & Staged Publish
- **Triggers:**
  - `push` to `main` (paths-ignore: `docs/**`, `**.md`, `spec/**`)
  - `workflow_dispatch` with optional input `release_version` (blank = auto-compute `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>`; explicit value = manual override)
- **Concurrency:** `group: release-main`, `cancel-in-progress: false` (serializes releases).
- **Local Default Version:** `gradle.properties` sets `version=spring-bootV4.1.3_26112026_0-SNAPSHOT` (overridable via `-PreleaseVersion=spring-bootV<boot>_<ddMMYYYY>_<buildNumber>`).
- **Boot-Aligned Version Computation Rules (`.github/scripts/compute-next-version.sh`):**
  1. Check commits since the latest `spring-bootV*` tag (when not manually dispatched): if all commits are non-releasable (`docs:`, `ci:`, `test:`, `style:` only), **skip release** (exit 0 without publishing). Releasable commits include `feat`, `fix`, `perf`, `refactor`, `build(deps)`, `chore(deps)`, or breaking changes.
  2. Read `<spring-boot-version>` (`springBoot`) from `gradle/libs.versions.toml` (e.g., `4.1.3`).
  3. Compute `<ddMMYYYY>` from UTC date (`date -u +%d%m%Y`, e.g., `26112026`).
  4. Resolve `<buildNumber>` from `GITHUB_RUN_NUMBER` (or, when run locally / colliding with an existing tag on the same day, increment past the highest existing `spring-bootV<boot>_<ddMMYYYY>_<N>` tag).
  5. Format version as `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>` (e.g., `spring-bootV4.1.3_26112026_1`).
- **Staged Publish to GitHub Packages (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`):**
  1. Re-verify via `uses: ./.github/workflows/ci.yml` (`workflow_call`) with `release_version: <NEXT_VERSION>` (ensures the exact tagged artifact coordinates pass all checks).
  2. Publish in strict order using `GITHUB_TOKEN` (`packages: write`):
     - Stage 1: `:platform:bom:publish`, `:platform:catalog:publish`
     - Stage 2: `:convention-plugins:publish` (embeds `<NEXT_VERSION>` into `META-INF/springboot-starters-version.properties` so `io.github.gsswain.starters.spring-boot-app` and `java-library` auto-import `springboot-starters-bom:<NEXT_VERSION>`)
     - Stage 3: All 16 starters (`starters/starter-*` and `starters/starter-*-test`)
  3. Create & push annotated git tag `<NEXT_VERSION>` (e.g., `spring-bootV4.1.3_26112026_1`).
  4. Create GitHub Release `<NEXT_VERSION>` with auto-generated release notes, consumer upgrade snippet (`id("io.github.gsswain.starters.spring-boot-app") version "<NEXT_VERSION>"`), and attached CycloneDX SBOM files.

#### 4. Documentation Standards
- Every doc file includes a concrete verification or copy-pasteable Gradle Kotlin DSL snippet using the verified Nov 2026 baseline (`Java 25`, `Gradle 9.9.2`, `Spring Boot 4.1.3`, `Spring Cloud GCP 8.3.1`).
- Every starter `README.md` uses a uniform 5-section template:
  1. Coordinates (`implementation` + `testImplementation`, zero versions)
  2. Auto-Configured Defaults
  3. Configuration Properties (`gsswain.<module>.*` table)
  4. Usage Example (Java 25 / Spring Boot 4)
  5. Test Starter & Testcontainers Behavior

---

## Testing Strategy

| Target | Verification Method |
|---|---|
| **GitHub Actions Workflows** | Lint with `actionlint` and `yamllint`; verify job dependency graph, least-privilege `permissions:`, and `env:` injection safety (zero untrusted `${{ github.event.* }}` inside `run:` scripts). |
| **Boot-Aligned Version Calculator (`compute-next-version.sh`)** | Automated shell test suite covering: `springBoot = "4.1.3"` + UTC date `26112026` + `GITHUB_RUN_NUMBER=1` -> `spring-bootV4.1.3_26112026_1`; collision/increment when same-day tag exists -> `_2`; Spring Boot bump to `4.1.4` -> `spring-bootV4.1.4_<ddMMYYYY>_<N>`; `docs:`/`ci:` only -> skip release; and manual `release_version` override. |
| **Consumer Smoke Test (`verify-consumer-smoke.sh`)** | Executed on every PR in `ci.yml`: publishes all modules to `mavenLocal()` with `-PreleaseVersion=spring-bootV4.1.3_26112026_0-ci`, creates a temporary external Gradle project outside the monorepo, applies `id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_0-ci"`, declares starters with **no versions**, and runs `./gradlew check`. |
| **Trivy & CycloneDX Gate** | Verified in CI by generating CycloneDX SBOMs (`build/reports/sbom/bom.json` under `build/reports/sbom/`) and running Trivy `v0.76.2` against both Gradle lockfiles/workspace and SBOMs, asserting exit code `0` on clean baseline. |
| **Documentation Accuracy** | Verify every file path, Gradle task name, plugin ID, artifact coordinate, and property key referenced in `README.md`, `docs/*.md`, and `starters/*/README.md` matches the actual codebase; check relative markdown links do not 404. |

---

## Boundaries

### Always
- Pin Trivy to `v0.76.2`, CycloneDX plugin to `3.6.1`, Java to `25` (Temurin), and Gradle to `9.9.2` via the Gradle Wrapper (`./gradlew`).
- Require `ci-gate` (covering Spotless, unit, ArchUnit, Pact, Testcontainers integration, JaCoCo >=80%/70%, PITest >=60%, CycloneDX + Trivy, and consumer smoke test) as a mandatory branch protection check on `main`.
- Restrict `dependabot-auto-merge.yml` to `github.actor == 'dependabot[bot]'` and **never** execute PR checkout code under `pull_request_target`.
- Publish `platform:bom`, `platform:catalog`, `convention-plugins`, and all 16 starters with the exact same Boot-aligned `<NEXT_VERSION>` (`spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>`) in a single atomic pipeline run.
- Attach generated CycloneDX SBOM artifacts to every GitHub Release.

### Ask First
- Before enabling automatic merging for `semver-major` Dependabot PRs (must remain manual review by default).
- Before adding Maven Central (Sonatype Central Portal) publishing or GPG artifact signing (deferred to V2; V1 publishes to GitHub Packages only).
- Before suppressing/ignoring a `HIGH` or `CRITICAL` CVE in `.trivyignore` (requires documented justification and expiration date).
- Before deviating from the `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>` versioning scheme.

### Never
- Never check out untrusted PR head code inside a `pull_request_target` workflow (prevents token exfiltration).
- Never merge a Dependabot PR or publish a release if any check (`spotlessCheck`, `test`, `archTest`, `contractTest`, `integrationTest`, `jacocoTestCoverageVerification`, `pitest`, Trivy `HIGH`/`CRITICAL`, or `consumer-smoke-test`) fails.
- Never hardcode Personal Access Tokens, GitHub App private keys, or GCP service account keys in workflows, scripts, or docs.
- Never allow `release.yml` to publish `-SNAPSHOT` versions or overwrite an existing immutable release tag `spring-bootV<boot>_<ddMMYYYY>_<buildNumber>`.

---

## Success Criteria

1. **CI Gate Enforcement:** Opening a PR runs `ci.yml` end-to-end and surfaces a single `ci-gate` status check covering Spotless, unit tests, ArchUnit, Pact, Testcontainers integration tests, JaCoCo (>=80% line / >=70% branch), PITest (>=60% mutation), CycloneDX SBOM + Trivy `v0.76.2`, and the isolated single-version consumer smoke test.
2. **Dependabot Automation Verified:**
   - `.github/dependabot.yml` passes GitHub Dependabot schema validation and groups updates cleanly for Gradle and GitHub Actions.
   - `dependabot-auto-merge.yml` auto-approves and enables squash auto-merge for `semver-patch`/`semver-minor` Dependabot PRs (defaulting to `GITHUB_TOKEN`, with optional GitHub App token if configured), and labels/skips `semver-major` PRs without merging.
3. **Automated Boot-Aligned Release & Publish Verified:**
   - `compute-next-version.sh` passes all unit tests (`spring-bootV4.1.3_26112026_1`, same-day build increment, Boot bump to `4.1.4`, `docs`/`ci` only -> no-op, explicit override).
   - Pushing a releasable commit to `main` or triggering `workflow_dispatch` runs `release.yml`, computes `spring-bootV<boot>_<ddMMYYYY>_<buildNumber>`, tags `<NEXT_VERSION>`, publishes `springboot-starters-bom`, `gsswain-starters-catalog`, `springboot-starters-convention-plugins`, and all 16 `springboot-starter-*` artifacts to `https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`, and creates a GitHub Release with release notes and attached SBOMs.
4. **Consumer Single-Version Proof in CI:** `consumer-smoke-test` passes in CI using an external temporary Gradle project that declares `id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_0-ci"` and zero version numbers on starter dependencies.
5. **Documentation Completeness:** Root `README.md`, all four `docs/*.md` guides (`architecture.md`, `consumer-guide.md`, `testing-and-quality.md`, `release-and-dependabot.md`), and all per-starter/platform/plugin `README.md` files exist, contain zero broken internal links, and match exact artifact coordinates, plugin IDs, and property prefixes.

---

## Out of Scope (Deferred)

- **Downstream consumer repo propagation & GitHub App secret setup:** Automatically opening version-bump PRs in downstream consumer repositories and provisioning a dedicated GitHub App (`RELEASE_APP_ID`/`RELEASE_APP_PRIVATE_KEY`) for cross-workflow Dependabot merge triggers are parked for V2. V1 defaults to `GITHUB_TOKEN` (with optional App token hooks if configured) and supports both `push` on `main` and `workflow_dispatch`.
- **Maven Central / Sonatype Central Portal publishing & GPG signing:** Deferred to V2 (V1 publishes to GitHub Packages).
- **Gradle Plugin Portal publishing (`plugins.gradle.org`):** Deferred to V2 (V1 consumers resolve `io.github.gsswain.starters.*` plugins from GitHub Packages via `pluginManagement`).
- **Automated rollback / un-publishing of broken packages:** GitHub Packages versions are immutable by design; rollback in V1 is a forward release (`git revert` -> next `spring-bootV<boot>_<ddMMYYYY>_<buildNumber>`).
- **SLSA Provenance / Cosign artifact attestation:** Deferred to V2.
- **Documentation site generator (Docusaurus / MkDocs / GitHub Pages):** Deferred to V2; V1 ships clean GitHub-rendered Markdown in `README.md` and `docs/`.

---

## Open Questions

1. **PITest CI Runtime Budget:** Running PITest across all 16 starters + 2 sample apps on every PR can take several minutes; confirm whether `pitest` runs full-repo on every PR or uses Gradle build cache + changed-module execution on PRs while running full-repo on `main` / `release.yml` (with `convention-plugins` configuring Gradle cacheable PITest inputs).
