#!/bin/bash
# Pin all third-party inputs. Keep binaries out of Git.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p .local/pose
cd .local/pose
fetch_blob() {
  local name="$1" repo="$2" blob="$3" expected="$4"
  if [ ! -f "$name" ]; then
    curl -fsSL --retry 2 --max-time 120 -H 'Accept: application/vnd.github.raw+json' \
      "https://api.github.com/repos/$repo/git/blobs/$blob" -o "$name.part"
    echo "$expected  $name.part" | shasum -a 256 -c -
    mv "$name.part" "$name"
  fi
  echo "$expected  $name" | shasum -a 256 -c -
}
sdk=airockchip/rknn-toolkit2
fetch_blob LICENSE-runtime "$sdk" fea68d235d6f24667bcb09fe78c0166ae8dd1ba4 d005b4a9a787ac1023fc7d353d9f263047e892b4edb9207303915e4a29b93c8e
fetch_blob rknn_api.h "$sdk" 0cc4fce2ed7e688d9497859288ccc277469d58a5 2d4160cd868efd7b83a72587e411c16d6972da5876e067bd73665cea778ce666
fetch_blob librknnrt.so "$sdk" 8a3765490e3b47b42e0aa99a057f67d39c6a370d 7ec1f56dd3f19981283a225a348ece974664e3678c50d47b254b012e56bd5e21
fetch_blob bus.jpg airockchip/rknn_model_zoo d8ef30bd2fc1f620e9348ddd3b03f7b7758dfacb fb4914d123d97c440cd127ef0e98d4bdc68cd88e2683657528928b4a34014e16
model=1781978327/rknn_yolov8_pose_Multithreading
fetch_blob LICENSE-model-repo "$model" 261eeb9e9f8b2b4b0d119366dda99c6fd7d35c64 c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4
fetch_blob pose.rknn "$model" 171080a1fbab209409c82e489cf1515ab1a9fa8b 99bcaeea4fb7a8b9a25d289d7a994ab990c3769912e631e130180904a7d11f13
