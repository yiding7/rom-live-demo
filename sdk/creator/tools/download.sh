# Sourced by xeo.sh after checking for local tools and required confirmations.
# Release metadata: Corretto SHA-256, GitHub release digests and Google repository2-3.xml.
case "$(uname -m)" in
    arm64)
        pyarch=aarch64; jarch=aarch64
        pyhash=3bd0bed8be496ce15ab7cd4e6d0426a43d72c238c3e101a618f078b8204ce937
        jhash=3e566c5b2760dc4f2199ac68b09a1b7c5381f228a336f3514a1aad4c113d474a ;;
    x86_64)
        pyarch=x86_64; jarch=x64
        pyhash=d09ad35535460dab4e0138ff7773c6d28694efa012898b5ae82d278e9d6f157d
        jhash=83095d9de2fe412151eede49e0373eeb5290bc0b82cc60cedb35e1da2d0a5ecc ;;
    *) echo "Unsupported Mac architecture"; exit 2 ;;
esac

install_archive() (
    set -euo pipefail
    url=$1
    expected=$2
    dest="$cache/$3"
    marker=$4
    archive="$cache/downloads/${url##*/}"
    mkdir -p "$cache/downloads" "$(dirname "$dest")"
    if [[ -e "$dest" ]]; then
        echo "已有不完整的工具目录 $dest，先检查并保留原目录再重试" >&2
        exit 1
    fi
    if [[ ! -f "$archive" ]]; then
        echo "Downloading ${url##*/}"
        for attempt in 1 2 3; do
            if curl -fLsS --proto '=https' --proto-redir '=https' --connect-timeout 60 --max-time 1800 -C - -o "$archive.part" "$url"; then
                break
            else
                status=$?
                if [[ $status == 33 && -f "$archive.part" ]]; then
                    mv "$archive.part" "$archive.unsupported.$$"
                fi
                if [[ $attempt == 3 ]]; then exit "$status"; fi
                sleep 2
            fi
        done
        mv "$archive.part" "$archive"
    fi
    alg=256
    if [[ ${#expected} == 40 ]]; then alg=1; fi
    if [[ $(shasum -a "$alg" < "$archive" | awk '{print $1}') != "$expected" ]]; then
        echo "校验失败，未解压 $archive" >&2
        mv "$archive" "$archive.rejected.$$"
        exit 1
    fi
    tmp=$(mktemp -d "$cache/unpack.XXXXXX")
    trap 'rm -rf "$tmp"' EXIT
    case "$archive" in
        *.zip) unzip -q "$archive" -d "$tmp" ;;
        *.tar.gz) tar -xzf "$archive" -C "$tmp" ;;
    esac
    roots=("$tmp"/*)
    [[ ${#roots[@]} == 1 && -e "${roots[0]}/$marker" ]] || { echo "Unexpected archive layout"; exit 1; }
    mv "${roots[0]}" "$dest"
)

repo=https://dl.google.com/android/repository
if [[ -z "$platform" ]]; then
    install_archive "$repo/platform-36.1_r01.zip" f87dc23b7ddba6934908da6cfb58fd5b258077ce platforms/android-36.1 android.jar
fi
if [[ -z "$tools" ]]; then
    install_archive "$repo/build-tools_r37_macosx.zip" eb080751b2b2028eb3604f571027d6f7b3c46321 build-tools/37.0.0 aapt2
fi
if [[ -z "$py" ]]; then
    install_archive "https://github.com/astral-sh/python-build-standalone/releases/download/20261211/cpython-3.12.16%2B20261211-$pyarch-apple-darwin-install_only_stripped.tar.gz" "$pyhash" python bin/python3
fi
if [[ -z "$jdk" ]]; then
    install_archive "https://corretto.aws/downloads/resources/21.0.13.1.2/amazon-corretto-21.0.13.1.2-macosx-$jarch.tar.gz" "$jhash" jdk Contents/Home/bin/javac
fi
