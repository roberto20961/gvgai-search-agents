#!/usr/bin/env bash
# Downloads GVGAI at a fixed commit, applies the one change the agents need and compiles everything.
set -euo pipefail
cd "$(dirname "$0")"

GVGAI_COMMIT=e58ff6597319155218759cc178931e05b81b524c

if [ ! -d gvgai ]; then
    git clone https://github.com/GAIGResearch/GVGAI.git gvgai
    git -C gvgai checkout -q "$GVGAI_COMMIT"
fi

# The real-time agents need more than GVGAI's default 2,000 ticks on the largest level
sed -i.bak 's/MAX_TIMESTEPS = 2000;/MAX_TIMESTEPS = 5000;/' gvgai/src/core/competition/CompetitionParameters.java

rm -rf build
mkdir build
find gvgai/src src -name "*.java" > build/sources.txt
javac -nowarn -encoding UTF-8 -cp gvgai/gson-2.6.2.jar -d build @build/sources.txt

echo "Done. Try: ./run.sh astar 6 --visual"
