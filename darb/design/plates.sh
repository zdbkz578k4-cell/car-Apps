#!/bin/sh
# Draws the pictures the app itself carries for the looks «المدينة» and «تيتانيوم» into plates/app/, and packs them into the app's resources (pack.py);
# then cuts and grades the photographs on the library's covers (photos.py, which fetches them the first time).
#   ./plates.sh [pixels to a unit, 1.25] [samples, 40] [only the pictures whose name holds this]
# Every picture is drawn around the gauge's middle: «wide» for lying screens up to 2.8:1, «tall» for upright ones. PY3D and PY2D as in make.sh.
set -e
cd "$(dirname "$0")"
K=${1:-1.25}; N=${2:-40}; ONLY=${3:-}; O=$PWD/plates/app; mkdir -p "$O"
WIDE=640,1440,300,440; TALL=460,460,430,1090; ROUND=260,260,260,260
draw() { # name, finish, units across, frame, scene and its settings
  n=$1; f=$2; u=$3; r=$4; s=$5; shift 5
  case "$n" in *"$ONLY"*) ;; *) return 0 ;; esac
  w=$(python3 -c "print(round($u*$K/2)*2)")
  "${PY3D:-python3}" "$s.py" "frame=$r" "w=$w" spp="$N" out="$O/$n.exr" "$@" | grep -E "^rendered|Error" || true
  "${PY2D:-python3}" post.py "$f" "$O/$n.exr" "$O/$n.png"
}
for t in night day; do
  [ $t = day ] && F=city_day || F=city
  draw city_${t}_wide $F 2080 $WIDE city time=$t
  draw city_${t}_tall $F 920 $TALL city time=$t
done
draw titan_night_wide titan_flat 2080 $WIDE titan part=panel
draw titan_night_tall titan_flat 920 $TALL titan part=panel
draw titan_day_wide silver 2080 $WIDE titan part=panel tone=silver
draw titan_day_tall silver 920 $TALL titan part=panel tone=silver
for on in off on; do
  draw dial_night_$on titan_flat 720 $ROUND titan part=dial state=$on
  draw dial_day_$on silver 720 $ROUND titan part=dial state=$on tone=silver
done
# The radio's covers, among the library's photographs (photos.py): an old receiver's scale in each look's light.
for l in city titan; do
  case "tuner_$l" in *"$ONLY"*) ;; *) continue ;; esac
  P=$PWD/plates/photos/tuner_$l; mkdir -p plates/photos
  "${PY3D:-python3}" tuner.py out="$P.exr" look=$l | grep -E "^rendered|Error" || true
  "${PY2D:-python3}" post.py tuner "$P.exr" "$P.png"
done
case "trail" in *"$ONLY"*) "${PY2D:-python3}" trail.py "$O/trail_night.webp" "$O/trail_day.webp" ;; esac
for l in city_night city_day titan_night titan_day; do case "town_$l" in *"$ONLY"*) node shot.cjs "town.html?look=$l" "$O/town_$l.png" 1 ;; esac; done
"${PY2D:-python3}" pack.py "$O"
"${PY2D:-python3}" photos.py
