# Dependencies and credits

[README](README.md) · [Русский](README.ru.md) · [Build guide](BUILD.md) · [Full notices](tools/tinyasr/NOTICE.md)

TembrBoard is a source-level integration built on PixelBoard 1.4.1. The repository contains the integration, tests, documentation and license texts. The local build obtains the upstream patch bundle and models separately.

## Included when you build an MPP

| Component | Purpose | License and provenance |
| --- | --- | --- |
| [PixelBoard 1.4.1](https://github.com/Akshayykadam/PixelBoard/tree/9b9ea97014d8dc1073dd05d6fff780b566a58d19) | Patch registry, Android extension, theme API and icons | [GPL-3.0-or-later notice](tools/tinyasr/LICENSES/PixelBoard-1.4.1.txt#L634-L641). © 2024–2026 Jason Wu, © 2026 Akshay Kadam. See the [contributors](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/README.md#acknowledgements--credits) and [upstream disclaimer](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/README.md#legal-disclaimer). |
| [TinyASR](https://github.com/dkaraush/tinyasr/tree/27a9038d667b49350b529dfcadb45c210f98be75) | Streaming Rust ASR library and `en-ru-uk.tzf.gz`. Other packs are optional. | [GPL-3.0-or-later for code and model files](https://github.com/dkaraush/tinyasr/blob/27a9038d667b49350b529dfcadb45c210f98be75/README.md#license). Dmytro Karaush and contributors. [Model card](https://huggingface.co/TelegramMessenger/TinyASR). |
| [Silero VAD v6.3](https://github.com/snakers4/silero-vad/tree/v6.3) | Voice activity detection, ONNX model from TinyASR | [MIT](tools/tinyasr/LICENSES/Silero-VAD-MIT.txt). © 2020–present Silero Team. |
| [Gson 2.14.0](https://github.com/google/gson) | JSON support inherited from PixelBoard | [Apache-2.0](tools/tinyasr/LICENSES/Gson-2.14.0.txt) |
| [Rust standard library](https://www.rust-lang.org/policies/licenses) and [Android NDK](https://developer.android.com/ndk) | Native runtime and toolchain components | [notices.py](tools/tinyasr/notices.py) collects the installed library, backtrace and NDK notices into `assets/tembrboard/LICENSES`. |

**Modifications** · TembrBoard changes package identity, patch selection, microphone routing and settings. It adds the Android editor bridge, the Echo toolbar, layout-based model selection and JNI. [prepare.py](tools/tinyasr/prepare.py) edits a build copy of TinyASR’s `src/session.rs` for Russian pauses and stop behavior. The weights remain unchanged. The PixelBoard components are adapted during local assembly using [Registry.java](tools/tinyasr/morphe/Registry.java) and [BuildExtension.java](tools/tinyasr/BuildExtension.java).

**Training credits** · TinyASR credits [ESPnet YODAS v3](https://huggingface.co/datasets/espnet/yodas3) ([CC BY 3.0](https://creativecommons.org/licenses/by/3.0/), see its per-source metadata) and [kotib.ai](https://kotib.ai/) for the Uzbek model. Training data is not part of this repository.

## Build and verification tools

| Tool | Tested version and role |
| --- | --- |
| [OpenJDK](https://openjdk.org/) | JDK 17 for compilation, Java 21 for the optional Manager host test |
| [Android SDK](https://developer.android.com/tools) | Platform 34, Build Tools 35.0.0, NDK 28.2.13676358. Provides D8, Clang, dexdump, aapt and zipalign |
| [Rust and Cargo](https://rustup.rs/) | 1.98.0, `aarch64-linux-android` target and `rust-docs` |
| [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop/tree/v1.16.0) | 1.16.0 API and dexlib2 from PixelBoard’s `tools/patcher.jar`. [Morphe notices](https://github.com/MorpheApp/morphe-desktop/blob/v1.16.0/NOTICE) |
| [ASM](https://asm.ow2.io/) | 9.7.1, bytecode editing, BSD-3-Clause |
| [R8](https://r8.googlesource.com/r8/) | 9.6.3, D8 conversion of the patch bundle, BSD-style license |
| [JSON-java](https://github.com/stleary/JSON-java/tree/20240303) | 20240303, JVM tests only |
| [JUnit](https://github.com/junit-team/junit4/tree/r4.13.2) and [Robolectric](https://github.com/robolectric/robolectric/tree/robolectric-4.14.1) | 4.13.2 and 4.14.1 for additional Android test sources. The quick host suite skips these. |
| Host utilities | Bash, Git, curl, GNU coreutils and Python 3.10+ standard library |

## Provided separately by the user

[Morphe Manager 2.11.0](https://github.com/MorpheApp/morphe-manager/releases/tag/v2.11.0) with [Patcher 2.9.0](https://github.com/MorpheApp/morphe-manager/blob/v2.11.0/gradle/libs.versions.toml) applies the patch. The target is Gboard `18.8.3.1022711984-release-arm64-v8a`. Gboard and Google services remain subject to their own terms. TembrBoard grants no rights to those components or third-party marks.

Before distributing any compiled result, review the [GPL](LICENSE), corresponding-source obligations and permissions for every component, including upstream artwork. [Source and attribution notices](tools/tinyasr/NOTICE.md) travel with the local bundle.
