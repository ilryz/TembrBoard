# Build TembrBoard locally

**Output** · `output/TembrBoard-1.4.1-tb9.1.mpp` and its `.sha256` checksum<br>
**Host** · x86-64 Linux or WSL 2 with Linux tools<br>
**Target** · Android ARM64, API 29 native runtime

[English installation guide](README.md#installation) · [Установка на русском](README.ru.md#установка) · [Dependencies](DEPENDENCIES.md)

## 1. Prepare the tools

Install Git, curl, a JDK with `javac`, Python 3.10+, [rustup](https://rustup.rs/) and the [Android command-line tools](https://developer.android.com/tools/sdkmanager). JDK 17 works for compilation. Use Java 21 for the optional Manager test. On WSL, keep the checkout under the Linux home directory for faster I/O.

For Ubuntu with a JDK available in the package repository, the host dependencies can be installed with the following command.

```bash
sudo apt-get install git curl ca-certificates python3 openjdk-17-jdk-headless
```

Set `ANDROID_HOME` to your SDK directory. If installing the Android command-line tools manually, put their `bin` and `lib` inside `$ANDROID_HOME/cmdline-tools/latest/`. Review any SDK license prompts yourself.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
sdkmanager --sdk_root="$ANDROID_HOME" "platforms;android-34" "build-tools;35.0.0" "ndk;28.2.13676358"
rustup toolchain install 1.98.0 --profile minimal
export RUSTUP_TOOLCHAIN=1.98.0
rustup target add aarch64-linux-android
rustup component add rust-docs
```

The build reads notices from the Rust documentation and the NDK. Leave Python assertions enabled for packaging and verification.

## 2. Build the patch

```bash
git clone https://github.com/ilryz/TembrBoard.git
cd TembrBoard
bash scripts/test.sh
bash scripts/build.sh
(cd output && sha256sum -c TembrBoard-1.4.1-tb9.1.mpp.sha256)
```

Only the last two commands are needed to build and check an existing checkout. Copy the `.mpp` file to your phone and [open it in Morphe Manager](README.md#installation). Keep the original file extension. **No Gboard APK, Google account, signing key or voice recording is needed to build the patch.**

The build fetches pinned Git objects and two JARs, exports the required files to a temporary directory, builds the native library and Android code, then assembles one Manager patch. Review [the dependency list](DEPENDENCIES.md) before running downloaded code. Individual input checksums are verified in the [build](tools/tinyasr/morphe/build.sh) and [packager](tools/tinyasr/morphe/bundle.py). ZIP timestamps and local toolchains can change the final hash. The generated checksum detects corruption in your own copy.

### Existing dependencies

To reuse local inputs, set any of the following variables before building. Paths must be absolute. Git clones must contain the pinned objects, including both compressed models. Missing objects in a partial clone may require network access.

| Variable | Expected value |
| --- | --- |
| `PIXELBOARD_DIR` | PixelBoard Git checkout containing commit `9b9ea97` |
| `TINYASR` | TinyASR Git checkout containing commit `27a9038` |
| `ASM_JAR`, `R8_JAR` | ASM 9.7.1 and R8 9.6.3 JAR files |
| `BUILD_TOOLS` | Android Build Tools directory, default `$ANDROID_HOME/build-tools/35.0.0` |
| `ANDROID_NDK_HOME` | NDK directory, default `$ANDROID_HOME/ndk/28.2.13676358` |
| `JSON_JAR` | JSON-java 20240303, used only by `scripts/test.sh` |

## 3. Verify with Manager locally (optional)

The host tests in `scripts/test.sh` cover streaming edits, cursor moves, punctuation at stop, audio buffering, Echo and the language catalogue. They run with just a JDK, Bash, sha256sum and curl or a local JSON JAR.

For a full patching test, supply your own authorized single Gboard APK and the [official Manager 2.11.0 APK](https://github.com/MorpheApp/morphe-manager/releases/tag/v2.11.0). Both stay on your machine. The test rejects files whose SHA-256 differs from [the tested inputs](tools/tinyasr/morphe/test-manager.py). Only run a trusted patch bundle.

```bash
export BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
export HOST_JAVA=/path/to/jdk-21/bin/java
python3 tools/tinyasr/morphe/test-manager.py \
  output/TembrBoard-1.4.1-tb9.1.mpp \
  /path/to/morphe-manager-2.11.0.apk /path/to/gboard.apk
```

The script runs the Manager JVM host, inspects the resulting package, classes, voice hooks, payload and 16 KiB alignment, then removes the temporary APK. It does not sign, install or start Android. See [the recorded run](tests/manager-2.11.0.txt).

## Troubleshooting

- **Missing Android tool** — check `ANDROID_HOME` and the installed SDK package versions. Use Linux binaries under WSL.
- **Missing Rust notices** — install `rust-docs` for the active toolchain. Check `rustup show`.
- **Dependency download failed** — check access to GitHub, Maven Central and Google Maven. Use the local variables above for cached dependencies. Keep the pinned versions and checksums intact.
- **Unexpected input file** — the host test accepts a specific pair of APKs. A split archive, a different release or a previously patched APK will fail this check.
- **Patch failed after an upstream change** — check the input version first. Port the hooks and rerun the verification tests before enabling other Gboard releases.

[Internal patch structure and Russian notes](tools/tinyasr/morphe/README.md)
