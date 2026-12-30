#!/bin/sh
# Draws the five looks into out/:  ./make.sh [width of the pictures] [samples]
# PY3D is a Python 3.11 with bpy (Blender 4.5), numpy<2 and shapely; PY2D one with numpy, scipy and opencv-python-headless.
set -e
cd "$(dirname "$0")"
W=${1:-1920}; N=${2:-32}; mkdir -p plates out
[ -f fonts/ReemKufi-700.ttf ] || python3 fonts.py
draw() { # scene, name of the plate, more settings
  s=$1; n=$2; shift 2
  "${PY3D:-python3}" "$s.py" spp="$N" out="$PWD/plates/$n.exr" "$@" | grep -E "^rendered|Error" || true
  "${PY2D:-python3}" post.py "$s" "plates/$n.exr" "plates/$n.png"
}
draw cover cover w=600 c=green k=4612 a=.40 deg=62
for s in city silk; do draw $s $s w="$W" h=$((W * 9 / 16)); done
for s in shamsa titan pearl; do for on in off on; do draw $s ${s}_$on w="$W" h=$((W * 9 / 16)) state=$on; done; done
for s in city shamsa titan silk pearl; do node shot.cjs $s.html out/$s.png; done
