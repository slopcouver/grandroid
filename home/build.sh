#!/bin/bash
# Build and sign projector E's home app. Same tools and key as the shared one.
exec env APP="$(cd "$(dirname "$0")" && pwd)" "$(dirname "$0")/../tools/build-app.sh"
