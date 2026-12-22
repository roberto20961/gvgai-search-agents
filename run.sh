#!/usr/bin/env bash
# Usage: ./run.sh <dfs|astar|rtastar|lrtastar> <level 0-8> [--visual]
set -euo pipefail
cd "$(dirname "$0")/gvgai"
java -cp ../build:gson-2.6.2.jar Runner "$@"
