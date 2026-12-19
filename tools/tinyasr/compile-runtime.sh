# Shared runtime build. Called by build-local.sh and morphe/build.sh after setup.
source "$D/extension-api.sh"
javac --release 11 -encoding UTF-8 -cp "$API" -d "$W/theme-api" "${EXT_API[@]}"
javac --release 11 -encoding UTF-8 -cp "$API:$W/theme-api" -d "$W/classes" "$D"/java/*.java
"$B/d8" --min-api 29 --lib "$API" --classpath "$W/theme-api" --output "$W/dex" "$W"/classes/local/pixelboard/asr/*.class
python3 "$D/prepare.py" "$A" "$W/asr"
(cd "$W/asr" && cargo build --offline --release --features c-api --target aarch64-linux-android)
"$NDK/aarch64-linux-android29-clang" -shared -fPIC -O3 \
    -Wl,-z,max-page-size=16384,--exclude-libs,ALL,--gc-sections,-z,defs,-soname,libpbtiny.so \
    -I"$A/include" "$D/tiny_jni.c" "$W/asr/target/aarch64-linux-android/release/libtinyasr.a" \
    -lm -ldl -llog -o "$W/libpbtiny.so"
"$NDK/llvm-strip" --strip-unneeded "$W/libpbtiny.so"
