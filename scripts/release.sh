#!/usr/bin/env bash
# NeoTV release helper. It reads the version from app/build.gradle.kts and the keystore from keystore.properties.
#
#   scripts/release.sh preview [--no-build] [--no-upload]
#       Runs the unit tests, builds the signed release APK, checks the signing key, package and version, copies the APK to
#       dist/NeoTV-<version>-preview.apk, and prints its size, MD5 and SHA-256.
#       Without --no-upload it also uploads the APK to GoFile and tmpfiles.org and prints the links.
#       It never commits or pushes.
#
#   scripts/release.sh publish ["Release notes"]
#       Run this only after the preview got your OK. It needs the GitHub CLI (gh), logged in.
#       The tree must be committed. It builds and checks the APK again, pushes main, and makes
#       GitHub Release v<version> with the APK as NeoTV-<version>-release.apk.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# The NeoTV release key. An APK with any other key must not go out.
EXPECTED_CERT="680ce9251a477986eaf98776427db19fb4b6cf5af4e31b612adf22b98af778e2"
PACKAGE_ID="${PACKAGE_ID:-app.neotv.tv}"
REPO="abrahamabin/neo-tv"
DIST="$ROOT/dist"

die() { echo "ERROR: $*" >&2; exit 1; }

if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/tools/android-sdk" ]; then export ANDROID_HOME="$HOME/tools/android-sdk"; fi
if [ -z "${JAVA_HOME:-}" ] && [ -d "$HOME/tools/jdk17" ]; then export JAVA_HOME="$HOME/tools/jdk17"; fi
[ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME" ] || die "Set ANDROID_HOME to the Android SDK folder."
[ -n "${JAVA_HOME:-}" ] && [ -d "$JAVA_HOME" ] || die "Set JAVA_HOME to a JDK 17 folder."
export PATH="$JAVA_HOME/bin:$PATH"
[ -f keystore.properties ] || die "keystore.properties is missing. The release APK must be signed."

BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
[ -n "$BUILD_TOOLS" ] || die "No Android build-tools found in $ANDROID_HOME."

VERSION="$(sed -nE 's/^[[:space:]]*versionName = "([^"]+)".*/\1/p' app/build.gradle.kts | head -1)"
VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode = ([0-9]+).*/\1/p' app/build.gradle.kts | head -1)"
[ -n "$VERSION" ] && [ -n "$VERSION_CODE" ] || die "Could not read versionCode and versionName from app/build.gradle.kts."

MODE="${1:-preview}"
if [ $# -gt 0 ]; then shift; fi

build_apk() {
    echo "Testing and building NeoTV $VERSION ($VERSION_CODE)..."
    ./gradlew :app:testReleaseUnitTest :app:assembleRelease --no-daemon --console=plain --max-workers=1 \
        -Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=640m -Dfile.encoding=UTF-8" \
        -Dgradle.parallel=false -Dkotlin.compiler.execution.strategy=in-process
}

# Checks the signing key, package and version of the built APK.
check_apk() {
    local apk="$1"
    [ -f "$apk" ] || die "No APK at $apk."
    local signer
    signer="$("$BUILD_TOOLS/apksigner" verify --print-certs "$apk" 2>/dev/null \
        | sed -nE 's/^Signer #1 certificate SHA-256 digest: ([0-9a-f]+)$/\1/p' | head -1 || true)"
    [ "$signer" = "$EXPECTED_CERT" ] || die "The APK is not signed with the NeoTV release key (got: ${signer:-none})."
    local badging
    badging="$("$BUILD_TOOLS/aapt2" dump badging "$apk")"
    if [[ "$badging" != *"package: name='$PACKAGE_ID' versionCode='$VERSION_CODE' versionName='$VERSION' "* ]]; then
        die "The APK is not $PACKAGE_ID $VERSION ($VERSION_CODE). Check app/build.gradle.kts and the package flags."
    fi
    echo "APK check passed: $PACKAGE_ID $VERSION (code $VERSION_CODE), release key."
}

print_apk_details() {
    local apk="$1"
    echo "APK:     $apk"
    echo "Size:    $(wc -c < "$apk" | tr -d ' ') bytes"
    echo "MD5:     $(md5sum "$apk" | cut -d' ' -f1)"
    echo "SHA-256: $(sha256sum "$apk" | cut -d' ' -f1)"
}

if [ "$MODE" = "preview" ]; then
    BUILD=1
    UPLOAD=1
    for arg in "$@"; do
        case "$arg" in
            --no-build) BUILD=0 ;;
            --no-upload) UPLOAD=0 ;;
            *) die "Unknown option: $arg" ;;
        esac
    done

    [ "$BUILD" = "1" ] && build_apk

    SRC="$ROOT/app/build/outputs/apk/release/app-release.apk"
    check_apk "$SRC"

    mkdir -p "$DIST"
    APK="$DIST/NeoTV-$VERSION-preview.apk"
    cp "$SRC" "$APK"
    print_apk_details "$APK"

    if [ "$UPLOAD" = "1" ]; then
        command -v python3 >/dev/null || die "python3 is needed to read the upload reply."

        echo "Uploading to GoFile..."
        GF_REPLY="$(curl -s -m 180 -F "file=@$APK" https://upload.gofile.io/uploadfile || true)"
        GF_PAGE="$(printf '%s' "$GF_REPLY" | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["downloadPage"])' 2>/dev/null || true)"
        GF_CODE="$(printf '%s' "$GF_REPLY" | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["code"])' 2>/dev/null || true)"
        if [ -n "$GF_PAGE" ] && [ -n "$GF_CODE" ]; then
            echo "GoFile page:   $GF_PAGE"
            echo "GoFile direct: https://gofile.io/d/$GF_CODE"
        else
            echo "GoFile upload failed. Upload $APK by hand."
        fi

        echo "Uploading to tmpfiles.org..."
        TF_REPLY="$(curl -s -F "file=@$APK" https://tmpfiles.org/api/v1/upload || true)"
        TF_URL="$(printf '%s' "$TF_REPLY" | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["url"])' 2>/dev/null || true)"
        if [ -n "$TF_URL" ]; then
            TF_DIRECT="$(curl -s -L "$TF_URL" | grep -o 'https\?://tmpfiles\.org/dl/[^"<> ]*' | head -1 || true)"
            echo "tmpfiles:      ${TF_DIRECT:-$TF_URL} (valid about 1 hour)"
        else
            echo "tmpfiles upload failed."
        fi
    fi

    echo "Next: test the preview on the TV. After the OK, commit your changes and run:"
    echo "  scripts/release.sh publish \"Release notes\""
elif [ "$MODE" = "publish" ]; then
    NOTES="${1:-NeoTV $VERSION}"
    command -v gh >/dev/null || die "The GitHub CLI (gh) is needed for publish."
    gh auth status >/dev/null 2>&1 || die "Run 'gh auth login' first."
    [ -z "$(git status --porcelain)" ] || die "Commit your changes first. The tree has uncommitted files."
    if gh release view "v$VERSION" --repo "$REPO" >/dev/null 2>&1; then
        die "Release v$VERSION already exists on GitHub."
    fi

    build_apk

    SRC="$ROOT/app/build/outputs/apk/release/app-release.apk"
    check_apk "$SRC"

    mkdir -p "$DIST"
    APK="$DIST/NeoTV-$VERSION-release.apk"
    cp "$SRC" "$APK"
    print_apk_details "$APK"

    git push origin main
    gh release create "v$VERSION" "$APK" --repo "$REPO" --title "NeoTV $VERSION" --notes "$NOTES"
    echo "Release v$VERSION is on GitHub: https://github.com/$REPO/releases/tag/v$VERSION"
else
    die "Unknown mode: $MODE. Use 'preview' or 'publish'."
fi
