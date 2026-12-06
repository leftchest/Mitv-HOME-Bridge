#!/bin/sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
ANDROID_HOME=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}

if [ -z "$ANDROID_HOME" ]; then
    echo "ANDROID_HOME or ANDROID_SDK_ROOT is required" >&2
    exit 1
fi

if [ -z "${BUILD_TOOLS:-}" ]; then
    BUILD_TOOLS=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d \
        | sort -V | tail -n 1)
fi

if [ -z "${PLATFORM:-}" ]; then
    PLATFORM=$(find "$ANDROID_HOME/platforms" -mindepth 1 -maxdepth 1 -type d \
        | sort -V | tail -n 1)
fi

ANDROID_JAR="$PLATFORM/android.jar"
AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"
VERSION_CODE=${VERSION_CODE:-3}
VERSION_NAME=${VERSION_NAME:-1.1.1}
BUILD_DIR="$ROOT/build/$VERSION_NAME-$VERSION_CODE"

for tool in "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER" "$ANDROID_JAR"; do
    if [ ! -e "$tool" ]; then
        echo "Missing build dependency: $tool" >&2
        exit 1
    fi
done

if ! command -v javac >/dev/null 2>&1; then
    echo "javac is required" >&2
    exit 1
fi

mkdir -p "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$ROOT/out"

find "$ROOT/src" -type f -name '*.java' | sort > "$BUILD_DIR/sources.list"
javac \
    -source 8 \
    -target 8 \
    -g:none \
    -encoding UTF-8 \
    -classpath "$ANDROID_JAR" \
    -d "$BUILD_DIR/classes" \
    @"$BUILD_DIR/sources.list"

CLASSES=$(find "$BUILD_DIR/classes" -type f -name '*.class' | sort)
"$D8" \
    --release \
    --min-api 21 \
    --lib "$ANDROID_JAR" \
    --output "$BUILD_DIR/dex" \
    $CLASSES

"$AAPT2" compile \
    --dir "$ROOT/res" \
    -o "$BUILD_DIR/resources.zip"

"$AAPT2" link \
    -o "$BUILD_DIR/base-unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$ROOT/AndroidManifest.xml" \
    --min-sdk-version 21 \
    --target-sdk-version 34 \
    --version-code "$VERSION_CODE" \
    --version-name "$VERSION_NAME" \
    "$BUILD_DIR/resources.zip"

cp "$BUILD_DIR/base-unsigned.apk" "$BUILD_DIR/with-dex.apk"
(
    cd "$BUILD_DIR/dex"
    zip -q -j "$BUILD_DIR/with-dex.apk" classes.dex
)

"$ZIPALIGN" -f 4 "$BUILD_DIR/with-dex.apk" "$BUILD_DIR/aligned.apk"

NAME="Mitv_HOME_Bridge_${VERSION_NAME}-${VERSION_CODE}"

if [ -n "${KEYSTORE:-}" ]; then
    : "${KEY_ALIAS:?KEY_ALIAS is required when KEYSTORE is set}"
    : "${KEYSTORE_PASS:?KEYSTORE_PASS is required when KEYSTORE is set}"
    : "${KEY_PASS:?KEY_PASS is required when KEYSTORE is set}"
    OUTPUT="$ROOT/out/${NAME}_release.apk"
    "$APKSIGNER" sign \
        --ks "$KEYSTORE" \
        --ks-key-alias "$KEY_ALIAS" \
        --ks-pass env:KEYSTORE_PASS \
        --key-pass env:KEY_PASS \
        --min-sdk-version 21 \
        --v1-signing-enabled true \
        --v2-signing-enabled true \
        --v3-signing-enabled true \
        --out "$OUTPUT" \
        "$BUILD_DIR/aligned.apk"
    "$APKSIGNER" verify --verbose "$OUTPUT"
    shasum -a 256 "$OUTPUT" > "$OUTPUT.sha256"
else
    OUTPUT="$ROOT/out/${NAME}_unsigned.apk"
    cp "$BUILD_DIR/aligned.apk" "$OUTPUT"
    echo "No KEYSTORE supplied; output is unsigned" >&2
fi

echo "$OUTPUT"
