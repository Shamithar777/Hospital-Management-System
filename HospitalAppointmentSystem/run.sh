#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
if [ ! -f target/hams-2.0.jar ]; then
  mvn -q package -DskipTests
fi
java -jar target/hams-2.0.jar
