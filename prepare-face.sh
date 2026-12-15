#!/bin/bash
# Debug APK only. Pin the model, interpreter and Java API independently.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p .local/face
cd .local/face
fetch() {
  local name="$1" url="$2" expected="$3"
  if [ ! -f "$name" ]; then
    curl -fsSL --retry 2 --max-time 120 "$url" -o "$name.part"
    echo "$expected  $name.part" | shasum -a 256 -c -
    mv "$name.part" "$name"
  fi
  echo "$expected  $name" | shasum -a 256 -c -
}
base=https://repo.maven.apache.org/maven2/org/tensorflow
fetch face_landmark.tflite https://storage.googleapis.com/mediapipe-assets/face_landmark.tflite 1055cb9d4a9ca8b8c688902a3a5194311138ba256bcc94e336d8373a5f30c814
fetch tensorflow-lite.aar "$base/tensorflow-lite/2.14.0/tensorflow-lite-2.14.0.aar" 709db81fbfba461b1ed27e9c1e83817c2d7cc60469074eaa36c88fb8dbea4886
fetch tensorflow-lite-api.aar "$base/tensorflow-lite-api/2.14.0/tensorflow-lite-api-2.14.0.aar" 1d1ffffe9d15969882c856249a3018ccd2199319e195a63b7b58699fc8cb836f
for lib in tensorflow-lite tensorflow-lite-api; do
  unzip -p "$lib.aar" classes.jar > "$lib.jar"
done
