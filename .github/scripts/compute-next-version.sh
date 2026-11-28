#!/usr/bin/env bash
set -euo pipefail

# Computes the Boot-aligned release version for gsswain-springboot-starters:
#   spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>
# Example:
#   spring-bootV4.1.3_26112026_1

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"

TOML_PATH="${REPO_ROOT}/gradle/libs.versions.toml"
DRY_RUN=false
FORCE=false
UTC_DATE=""
BUILD_NUMBER=""
EXPLICIT_VERSION=""
GITHUB_OUTPUT_PATH="${GITHUB_OUTPUT:-}"

usage() {
  cat <<'EOF'
Usage: compute-next-version.sh [options]

Options:
  --dry-run                  Print detailed calculation output without mutating state
  --force                    Always emit should_release=true (ignore non-releasable commit filter)
  --toml <path>              Path to libs.versions.toml (default: gradle/libs.versions.toml)
  --date <ddMMYYYY>          Override UTC date (default: date -u +%d%m%Y)
  --build-number <number>    Override build number (default: GITHUB_RUN_NUMBER or next tag index)
  --release-version <ver>    Explicit manual release version override (must not end with -SNAPSHOT)
  --github-output <path>     Write key=value outputs to specified file (defaults to $GITHUB_OUTPUT)
  -h, --help                 Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run)
      DRY_RUN=true
      shift
      ;;
    --force)
      FORCE=true
      shift
      ;;
    --toml)
      [[ $# -ge 2 ]] || { echo "Missing value for --toml" >&2; exit 2; }
      TOML_PATH="$2"
      shift 2
      ;;
    --date)
      [[ $# -ge 2 ]] || { echo "Missing value for --date" >&2; exit 2; }
      UTC_DATE="$2"
      shift 2
      ;;
    --build-number)
      [[ $# -ge 2 ]] || { echo "Missing value for --build-number" >&2; exit 2; }
      BUILD_NUMBER="$2"
      shift 2
      ;;
    --release-version)
      [[ $# -ge 2 ]] || { echo "Missing value for --release-version" >&2; exit 2; }
      EXPLICIT_VERSION="$2"
      shift 2
      ;;
    --github-output)
      [[ $# -ge 2 ]] || { echo "Missing value for --github-output" >&2; exit 2; }
      GITHUB_OUTPUT_PATH="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

if [[ ! -f "${TOML_PATH}" ]]; then
  echo "ERROR: Version catalog not found at ${TOML_PATH}" >&2
  exit 1
fi

SPRING_BOOT_VERSION="$(
  awk '
    /^\[versions\]/ { in_versions = 1; next }
    /^\[/ { in_versions = 0 }
    in_versions && /^[[:space:]]*spring-boot[[:space:]]*=/ {
      val = $0
      sub(/^[^"]*"/, "", val)
      sub(/".*$/, "", val)
      print val
      exit
    }
  ' "${TOML_PATH}"
)"

if [[ -z "${SPRING_BOOT_VERSION}" ]]; then
  echo "ERROR: Could not parse spring-boot version from ${TOML_PATH}" >&2
  exit 1
fi

if [[ -z "${UTC_DATE}" ]]; then
  UTC_DATE="$(date -u +%d%m%Y)"
fi

if ! [[ "${UTC_DATE}" =~ ^[0-9]{8}$ ]]; then
  echo "ERROR: UTC date must be in ddMMYYYY format (got '${UTC_DATE}')" >&2
  exit 1
fi

IN_GIT_REPO=false
if git -C "${REPO_ROOT}" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  IN_GIT_REPO=true
fi

SHOULD_RELEASE=true
SKIP_REASON=""

if [[ -n "${EXPLICIT_VERSION}" ]]; then
  if [[ "${EXPLICIT_VERSION}" == *-SNAPSHOT ]]; then
    echo "ERROR: Release version must not be a SNAPSHOT ('${EXPLICIT_VERSION}')" >&2
    exit 1
  fi
  if [[ "${IN_GIT_REPO}" == "true" ]] && git -C "${REPO_ROOT}" rev-parse -q --verify "refs/tags/${EXPLICIT_VERSION}" >/dev/null 2>&1; then
    echo "ERROR: Release tag '${EXPLICIT_VERSION}' already exists" >&2
    exit 1
  fi
  NEXT_VERSION="${EXPLICIT_VERSION}"
else
  # Determine whether there are releasable commits since the last release tag
  if [[ "${FORCE}" != "true" && "${IN_GIT_REPO}" == "true" ]]; then
    if git -C "${REPO_ROOT}" rev-parse --verify HEAD >/dev/null 2>&1; then
      LAST_TAG="$(git -C "${REPO_ROOT}" tag --list 'spring-bootV*' --sort=-creatordate | head -n 1 || true)"
      if [[ -n "${LAST_TAG}" ]]; then
        COMMIT_RANGE="${LAST_TAG}..HEAD"
        COMMIT_SUBJECTS="$(git -C "${REPO_ROOT}" log "${COMMIT_RANGE}" --format=%s || true)"
        if [[ -z "${COMMIT_SUBJECTS}" ]]; then
          SHOULD_RELEASE=false
          SKIP_REASON="no new commits since ${LAST_TAG}"
        else
          HAS_RELEASABLE=false
          BREAKING_RE='^[a-zA-Z]+(\([^)]*\))?!:'
          NON_RELEASABLE_RE='^(docs|ci|test|style)(\([^)]*\))?:'
          while IFS= read -r subject; do
            [[ -z "${subject}" ]] && continue
            # Breaking changes (!:) are always releasable
            if [[ "${subject}" =~ ${BREAKING_RE} ]]; then
              HAS_RELEASABLE=true
              break
            fi
            # Non-releasable prefixes: docs, ci, test, style
            if [[ "${subject}" =~ ${NON_RELEASABLE_RE} ]]; then
              continue
            fi
            HAS_RELEASABLE=true
            break
          done <<< "${COMMIT_SUBJECTS}"

          if [[ "${HAS_RELEASABLE}" != "true" ]]; then
            SHOULD_RELEASE=false
            SKIP_REASON="only non-releasable commits (docs/ci/test/style) since ${LAST_TAG}"
          fi
        fi
      fi
    fi
  fi

  if [[ -z "${BUILD_NUMBER}" ]]; then
    BUILD_NUMBER="${GITHUB_RUN_NUMBER:-1}"
  fi

  if ! [[ "${BUILD_NUMBER}" =~ ^[0-9]+$ ]]; then
    echo "ERROR: Build number must be a non-negative integer (got '${BUILD_NUMBER}')" >&2
    exit 1
  fi

  PREFIX="spring-bootV${SPRING_BOOT_VERSION}_${UTC_DATE}_"
  CANDIDATE_NUM="${BUILD_NUMBER}"

  # Ensure we never collide with an existing immutable git tag on the same UTC day
  if [[ "${IN_GIT_REPO}" == "true" ]]; then
    if git -C "${REPO_ROOT}" rev-parse -q --verify "refs/tags/${PREFIX}${CANDIDATE_NUM}" >/dev/null 2>&1; then
      MAX_EXISTING=0
      while IFS= read -r existing_tag; do
        [[ -z "${existing_tag}" ]] && continue
        suffix="${existing_tag#${PREFIX}}"
        if [[ "${suffix}" =~ ^[0-9]+$ ]] && (( suffix > MAX_EXISTING )); then
          MAX_EXISTING="${suffix}"
        fi
      done < <(git -C "${REPO_ROOT}" tag --list "${PREFIX}*")
      if (( CANDIDATE_NUM <= MAX_EXISTING )); then
        CANDIDATE_NUM=$(( MAX_EXISTING + 1 ))
      fi
    fi
  fi

  NEXT_VERSION="${PREFIX}${CANDIDATE_NUM}"
fi

if [[ -n "${GITHUB_OUTPUT_PATH}" ]]; then
  {
    echo "should_release=${SHOULD_RELEASE}"
    echo "version=${NEXT_VERSION}"
    echo "tag=${NEXT_VERSION}"
    echo "spring_boot_version=${SPRING_BOOT_VERSION}"
  } >> "${GITHUB_OUTPUT_PATH}"
fi

if [[ "${DRY_RUN}" == "true" ]]; then
  echo "spring_boot_version=${SPRING_BOOT_VERSION}"
  echo "utc_date=${UTC_DATE}"
  echo "should_release=${SHOULD_RELEASE}"
  if [[ -n "${SKIP_REASON}" ]]; then
    echo "skip_reason=${SKIP_REASON}"
  fi
  echo "version=${NEXT_VERSION}"
else
  echo "${NEXT_VERSION}"
fi
