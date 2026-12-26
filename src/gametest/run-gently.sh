#!/bin/sh
# Runs all unit tests and all arena tests without making the computer hot: only on the efficient cores of the processor (if it has
# such cores) and with low priority. Takes a little longer than "gradlew test runGameTestServer".
# Everything after the name of the script goes to Gradle, for example: sh src/gametest/run-gently.sh --offline
cd "$(dirname "$0")/../.." || exit 1
cores=$(cat /sys/devices/cpu_atom/cpus 2>/dev/null)
if [ -n "$cores" ] && command -v taskset >/dev/null; then
    exec taskset -c "$cores" nice -n 10 sh gradlew "$@" test runGameTestServer
fi
exec nice -n 10 sh gradlew "$@" test runGameTestServer
