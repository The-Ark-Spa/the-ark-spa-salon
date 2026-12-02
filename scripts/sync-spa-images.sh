#!/usr/bin/env bash
set -euo pipefail
mkdir -p assets
fetch() {
  local id="$1" width="$2" output="$3"
  curl --fail --location --silent --show-error --retry 3 --retry-delay 2 \
    "https://images.unsplash.com/${id}?auto=format&fit=crop&w=${width}&q=90" \
    --output "assets/${output}"
  test -s "assets/${output}"
  file "assets/${output}" | grep -Eq 'JPEG image data|Web/P image|PNG image data'
}
fetch photo-1544161515-4ab6ce6db874 1400 spa-gallery-01.jpg
fetch photo-1515377905703-c4788e51af15 1600 spa-gallery-02.jpg
fetch photo-1570172619644-dfd03ed5d881 1400 spa-gallery-03.jpg
fetch photo-1519823551278-64ac92734fb1 1400 spa-gallery-04.jpg
fetch photo-1540555700478-4be289fbecef 1600 spa-gallery-05.jpg
fetch photo-1600334089648-b0d9d3028eb2 1400 spa-gallery-06.jpg
echo "Downloaded and verified six local spa images."
