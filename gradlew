#!/bin/sh
set -e
DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
GRADLE_APP_HOME="$DIR"
exec gradle -p "$GRADLE_APP_HOME" "$@"
