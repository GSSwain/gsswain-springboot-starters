#!/usr/bin/env bash
set -euo pipefail

# Isolated external consumer smoke test proving the Single-Version Consumer Contract:
#   - Applies ONLY id("io.github.gsswain.starters.spring-boot-app") version "<VERSION>"
#   - Declares ZERO version numbers on any starter or Spring Boot dependency
#   - Resolves BOM, convention-plugins, starter-core, starter-web, and starter-web-test from mavenLocal()
#   - Passes ./gradlew check (Spotless, JUnit 6 unit test, JaCoCo >=80%/70%)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"

RELEASE_VERSION=""
WORK_DIR=""
KEEP_WORK_DIR=false

usage() {
  cat <<'EOF'
Usage: verify-consumer-smoke.sh [options] [releaseVersion]

Options:
  --work-dir <dir>    Directory to create the isolated consumer project in
  --keep              Do not delete temporary consumer directory on exit
  -h, --help          Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --work-dir)
      [[ $# -ge 2 ]] || { echo "Missing value for --work-dir" >&2; exit 2; }
      WORK_DIR="$2"
      shift 2
      ;;
    --keep)
      KEEP_WORK_DIR=true
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    -*)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
    *)
      RELEASE_VERSION="$1"
      shift
      ;;
  esac
done

if [[ -z "${RELEASE_VERSION}" ]]; then
  SPRING_BOOT_VERSION="$(bash "${SCRIPT_DIR}/compute-next-version.sh" --dry-run | awk -F= '$1=="spring_boot_version"{print $2}')"
  UTC_DATE="$(date -u +%d%m%Y)"
  RELEASE_VERSION="spring-bootV${SPRING_BOOT_VERSION}_${UTC_DATE}_0-ci"
fi

CREATED_TEMP=false
if [[ -z "${WORK_DIR}" ]]; then
  BASE_TMP="${RUNNER_TEMP:-${TMPDIR:-/tmp}}"
  WORK_DIR="$(mktemp -d "${BASE_TMP%/}/gsswain-consumer-smoke.XXXXXX")"
  CREATED_TEMP=true
else
  mkdir -p "${WORK_DIR}"
fi

cleanup() {
  if [[ "${CREATED_TEMP}" == "true" && "${KEEP_WORK_DIR}" != "true" ]]; then
    rm -rf "${WORK_DIR}"
  fi
}
trap cleanup EXIT

echo "==> Creating isolated single-version consumer project in ${WORK_DIR}"
echo "==> Testing starter platform version: ${RELEASE_VERSION}"

# Copy Gradle wrapper from monorepo so Gradle 9.9.2 is used deterministically
cp "${REPO_ROOT}/gradlew" "${WORK_DIR}/gradlew"
cp "${REPO_ROOT}/gradlew.bat" "${WORK_DIR}/gradlew.bat"
chmod +x "${WORK_DIR}/gradlew"
mkdir -p "${WORK_DIR}/gradle/wrapper"
cp -R "${REPO_ROOT}/gradle/wrapper/." "${WORK_DIR}/gradle/wrapper/"

cat > "${WORK_DIR}/settings.gradle.kts" <<'EOF'
pluginManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()
        mavenCentral()
    }
}

rootProject.name = "external-consumer-smoke"
EOF

cat > "${WORK_DIR}/build.gradle.kts" <<EOF
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "${RELEASE_VERSION}"
}

group = "com.example.smoke"
version = "1.0.0"

dependencies {
    // ZERO version numbers — all managed by springboot-starters-bom auto-imported by spring-boot-app
    implementation("io.github.gsswain.starters:springboot-starter-web")
    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
}
EOF

mkdir -p "${WORK_DIR}/src/main/java/com/example/smoke"
mkdir -p "${WORK_DIR}/src/test/java/com/example/smoke"

cat > "${WORK_DIR}/src/main/java/com/example/smoke/SmokeApplication.java" <<'EOF'
package com.example.smoke;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SmokeApplication {

  public static void main(String[] args) {
    SpringApplication.run(SmokeApplication.class, args);
  }
}
EOF

cat > "${WORK_DIR}/src/main/java/com/example/smoke/GreetingService.java" <<'EOF'
package com.example.smoke;

import org.springframework.stereotype.Service;

@Service
public class GreetingService {

  public String greet(String name) {
    if (name == null || name.isBlank()) {
      return "Hello, world!";
    }
    return "Hello, " + name.trim() + "!";
  }
}
EOF

cat > "${WORK_DIR}/src/test/java/com/example/smoke/GreetingServiceTest.java" <<'EOF'
package com.example.smoke;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GreetingServiceTest {

  private final GreetingService service = new GreetingService();

  @Test
  void greetsNamedUser() {
    assertThat(service.greet("Spring Boot 4")).isEqualTo("Hello, Spring Boot 4!");
  }

  @Test
  void fallsBackForBlankOrNullName() {
    assertThat(service.greet(null)).isEqualTo("Hello, world!");
    assertThat(service.greet("   ")).isEqualTo("Hello, world!");
  }
}
EOF

echo "==> Verifying single-version dependency resolution"
DEPS_OUTPUT="$(
  cd "${WORK_DIR}" && ./gradlew --no-daemon dependencies --configuration runtimeClasspath
)"

if ! grep -Fq "io.github.gsswain.starters:springboot-starter-core" <<< "${DEPS_OUTPUT}"; then
  echo "ERROR: Expected auto-added springboot-starter-core on runtimeClasspath" >&2
  exit 1
fi
if ! grep -Fq "io.github.gsswain.starters:springboot-starter-web" <<< "${DEPS_OUTPUT}"; then
  echo "ERROR: Expected springboot-starter-web on runtimeClasspath" >&2
  exit 1
fi
if ! grep -Fq "${RELEASE_VERSION}" <<< "${DEPS_OUTPUT}"; then
  echo "ERROR: Expected resolved artifacts to carry version ${RELEASE_VERSION}" >&2
  exit 1
fi

echo "==> Running isolated consumer ./gradlew check (Spotless, JUnit 6, JaCoCo)"
(
  cd "${WORK_DIR}"
  ./gradlew --no-daemon check --stacktrace
)

echo "==> External single-version consumer smoke test PASSED for ${RELEASE_VERSION}"
