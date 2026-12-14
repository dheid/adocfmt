#!/bin/sh
# Launcher for adocfmt
set -e
exec java -jar /usr/share/adocfmt/adocfmt.jar "$@"
