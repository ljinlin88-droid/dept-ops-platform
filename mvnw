#!/bin/sh
# Maven Wrapper (only-script distribution, Apache Maven 3.9.9)
set -e

SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
PROPS_FILE="$SCRIPT_DIR/.mvn/wrapper/maven-wrapper.properties"

# Auto-detect JDK 17 on macOS if JAVA_HOME is not set
if [ -z "$JAVA_HOME" ]; then
  if [ -d "/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home" ]; then
    JAVA_HOME="/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home"
    export JAVA_HOME
  elif [ -x "/usr/libexec/java_home" ]; then
    DETECTED_JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
    if [ -n "$DETECTED_JAVA_HOME" ]; then
      JAVA_HOME="$DETECTED_JAVA_HOME"
      export JAVA_HOME
    fi
  fi
fi

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  PATH="$JAVA_HOME/bin:$PATH"
  export PATH
fi

# If system mvn exists and is >= 3.6, allow override with USE_SYSTEM_MVN=1
if [ "${USE_SYSTEM_MVN:-0}" = "1" ] && command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi

DIST_URL="$(grep '^distributionUrl=' "$PROPS_FILE" | cut -d'=' -f2-)"
DIST_FILE="$(basename "$DIST_URL")"
DIST_NAME="${DIST_FILE%-bin.zip}"

MAVEN_USER_HOME="${MAVEN_USER_HOME:-$HOME/.m2}"
DIST_BASE="$MAVEN_USER_HOME/wrapper/dists/$DIST_NAME"
MVN_HOME="$DIST_BASE/$DIST_NAME"
MVN_BIN="$MVN_HOME/bin/mvn"

if [ ! -x "$MVN_BIN" ]; then
  mkdir -p "$DIST_BASE"
  TMP_ZIP="$DIST_BASE/$DIST_FILE.part"
  echo "[mvnw] Downloading $DIST_URL ..." >&2
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$DIST_URL" -o "$TMP_ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -qO "$TMP_ZIP" "$DIST_URL"
  else
    echo "[mvnw] ERROR: curl or wget is required to download Maven." >&2
    exit 1
  fi
  unzip -qo "$TMP_ZIP" -d "$DIST_BASE"
  rm -f "$TMP_ZIP"
  chmod +x "$MVN_BIN"
fi

exec "$MVN_BIN" "$@"
