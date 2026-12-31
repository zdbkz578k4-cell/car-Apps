#!/bin/sh
# Makes the film again:  ./make.sh [film.mp4]
# PY is a Python 3.13 with bpy 5.3, numpy, opencv-python-headless and Pillow with raqm; Node with Playwright and Chromium,
# ffmpeg and what builds the app are needed as well. DARB_FILM is the folder for the big things (4 GB), or out/ beside this.
set -e
cd "$(dirname "$0")"; PY=${PY:-python3}
export DARB_FILM="${DARB_FILM:-$PWD/out}" PYTHONPATH="$PWD"
mkdir -p "$DARB_FILM/map" "$DARB_FILM/plate"
# the town of the map, and the drive through it
$PY drive.py
node map.cjs night wide 0 600 1; for look in night day steel; do node map.cjs $look card 0 300 1; done
# the app's own screens, touched as a hand would (app/src/mockups/java/app/darb/car/Film.kt)
# four at a time; should one come out without all its pictures, film it again by itself: --tests 'app.darb.car.*Film*.titanium'
(cd ../.. && ./build.sh -Pmockups --no-configuration-cache --init-script "$OLDPWD/film.init.gradle.kts" :app:testDebugUnitTest --tests 'app.darb.car.*Film*')
# the cabin from each of the camera's places, each light by itself
for place in front drive both near rail seat low plug; do $PY cabin.py $place 0 1 1 75 20 "$DARB_FILM/plate"; done
# the sound, the pictures (four at a time), and the film
$PY cues.py; $PY sound.py "$DARB_FILM/cues.json" "$DARB_FILM/sound.wav"
for part in "0 880" "880 1760" "1760 2640" "2640 3520"; do $PY render.py $part & done; wait
ffmpeg -y -v error -framerate 30 -i "$DARB_FILM/out/%04d.jpg" -i "$DARB_FILM/sound.wav" \
  -vf "scale=in_range=full:out_range=tv:in_color_matrix=bt601:out_color_matrix=bt709:flags=lanczos+accurate_rnd+full_chroma_int,format=yuv420p" \
  -c:v libx264 -preset slow -crf 23 -profile:v high -level 4.1 -maxrate 12M -bufsize 24M -g 60 -tune film \
  -color_primaries bt709 -color_trc bt709 -colorspace bt709 -color_range tv -c:a aac -b:a 192k -movflags +faststart -shortest "${1:-$DARB_FILM/darb.mp4}"
