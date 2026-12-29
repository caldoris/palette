#!/bin/sh
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
TOOLS="$HERE/.tools"
VER=7.6.4
if [ -z "$JAVA17_HOME" ]; then
  if command -v java >/dev/null 2>&1; then JAVA17_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"; fi
fi
if [ -z "$JAVA17_HOME" ] || [ ! -x "$JAVA17_HOME/bin/java" ]; then echo "Set JAVA17_HOME to a JDK 17."; exit 1; fi
if [ ! -x "$TOOLS/gradle-$VER/bin/gradle" ]; then
  mkdir -p "$TOOLS"
  echo "Downloading Gradle $VER - one time only..."
  if command -v curl >/dev/null 2>&1; then curl -fL "https://services.gradle.org/distributions/gradle-$VER-bin.zip" -o "$TOOLS/gradle.zip"; else wget -O "$TOOLS/gradle.zip" "https://services.gradle.org/distributions/gradle-$VER-bin.zip"; fi
  unzip -q -o "$TOOLS/gradle.zip" -d "$TOOLS" && rm "$TOOLS/gradle.zip"
fi
JAVA_HOME="$JAVA17_HOME" exec "$TOOLS/gradle-$VER/bin/gradle" -Dorg.gradle.java.home="$JAVA17_HOME" "$@"
