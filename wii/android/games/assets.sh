#!/bin/bash
# The pages live in lab/ and lab/games/. The front page, Long Tails, Woolly Owls, Boots and Feathers, Ducks in a Row and Follow the Goose are drawn natively. This copies them into the app, so there is one source.
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p assets
cp ../../lean.html ../../lean.mjs ../../games/long-tails.jpg ../../games/woolly-owls.jpg ../../games/boots-and-feathers.jpg ../../games/ducks-in-a-row.jpg ../../games/follow-the-goose.jpg assets/
