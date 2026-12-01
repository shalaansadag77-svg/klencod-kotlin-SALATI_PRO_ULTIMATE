#!/bin/sh
# Gradle start up script for POSIX (Salati Pro)
APP_HOME=$(cd "$(dirname "$0")" && pwd -P)
CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar
if [ -n "$JAVA_HOME" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi
if [ ! -f "$CLASSPATH" ]; then
    if command -v gradle >/dev/null 2>&1; then
        exec gradle "$@"
    else
        echo "ERROR: gradle/wrapper/gradle-wrapper.jar not found and system gradle is unavailable."
        echo "Run 'gradle wrapper' or open this project in Klencod IDE / Android Studio to bootstrap Gradle."
        exit 1
    fi
fi
exec "$JAVACMD" -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
