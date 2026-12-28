#!/usr/bin/env bash
set -euo pipefail
dir=app/src/main/assets
mkdir -p "$dir"
base=https://raw.githubusercontent.com/rastikerdar/vazirmatn/v33.003
for weight in Regular Bold; do
  curl --fail --location --retry 3 "$base/fonts/ttf/Vazirmatn-$weight.ttf" -o "$dir/Vazirmatn-$weight.ttf"
done
curl --fail --location --retry 3 "$base/OFL.txt" -o "$dir/OFL.txt"
