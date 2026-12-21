#!/bin/sh
set -e
javac -d out src/triage/*.java test/Tests.java
if [ "$1" = "test" ]; then java -cp out Tests; else java -cp out triage.App; fi
