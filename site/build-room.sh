#!/bin/sh
# Bundles the 3D room's code with three.js into public/room.js. Only needed after changing src/room.js.
# THREE = a folder holding node_modules/three, ESBUILD = the esbuild program. Nothing is downloaded.
set -e; cd "$(dirname "$0")"
: "${THREE:?set THREE to a folder that has node_modules/three}" "${ESBUILD:?set ESBUILD to an esbuild program}"
NODE_PATH="$THREE/node_modules" "$ESBUILD" src/room.js --bundle --minify --format=esm --target=es2022 --legal-comments=inline --outfile=public/room.js
