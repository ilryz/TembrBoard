# TembrBoard 1.4.1-tb9.1 · third-party notices

Updated 2026-12-19. This document identifies components and changes. It grants no permission to redistribute Gboard, its assets, the combined APK, or access to Google services.

## TembrBoard changes

The TembrBoard additions in tools/tinyasr use GNU GPL version 3 or any later version (SPDX GPL-3.0-or-later). They are provided without warranty. The license applies to the covered source. Rights to other components remain with their respective holders.

Changes dated 2026-12-19 include dictation routing and engine selection, the Android editor bridge, streaming corrections, the Echo voice panel, language selection, model storage, JNI and build scripts. The local patch changes the application label and package, amends the PixelBoard extension and Android code during assembly, and leaves APK signing to the user’s installation tool.

## PixelBoard

[PixelBoard 1.4.1](https://github.com/Akshayykadam/PixelBoard/tree/9b9ea97014d8dc1073dd05d6fff780b566a58d19) and its [contributors](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/README.md#acknowledgements--credits)

Copyright (C) 2024-2026 Jason Wu (@jasonwu1994)<br>
Copyright (C) 2026 Akshay Kadam (@Akshayykadam)

Keep the [original license and notices](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/LICENSE) intact. Its application notice specifies GPL version 3 or later. Consult the [additional README disclaimer](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/README.md#legal-disclaimer) concerning personal and educational use. This document does not impose an extra restriction on GPL-covered work.

## TinyASR

[TinyASR](https://github.com/dkaraush/tinyasr/tree/27a9038d667b49350b529dfcadb45c210f98be75) by [Dmytro Karaush](https://github.com/dkaraush) and contributors. See [model information](https://huggingface.co/TelegramMessenger/TinyASR). The pinned [license statement](https://github.com/dkaraush/tinyasr/blob/27a9038d667b49350b529dfcadb45c210f98be75/README.md#license) covers code and model files under GPL-3.0-or-later. The locally built patch statically links the library. It includes the en-ru-uk ASR pack. Other supported language packs are optional.

On 2026-12-19 TembrBoard changed Russian pause punctuation and finalization in a build copy of src/session.rs using prepare.py. The model weights were not modified. The Android editing layer handles final punctuation separately.

The upstream project credits [ESPnet YODAS v3](https://huggingface.co/datasets/espnet/yodas3) under [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/) as a primary training source with per-source metadata, and [kotib.ai](https://kotib.ai/) for collaboration on the Uzbek model. Training data is not shipped here.

## Silero VAD

[Silero VAD v6.3](https://github.com/snakers4/silero-vad/tree/v6.3) by Silero Team. Copyright (c) 2020-present Silero Team. The full MIT notice is in [LICENSES/Silero-VAD-MIT.txt](LICENSES/Silero-VAD-MIT.txt). Preserve that notice alongside copies of the VAD model. The decompressed ONNX SHA-256 is f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31.

## Toolchain and third-party notices

The local TembrBoard 1.4.1-tb9.1 MPP (2026-12-19) adapts the PixelBoard 1.4.1 registry, app identifier and label. It adds a single selection for Gboard 18.8.3 ARM64, voice runtime, TinyASR and notices. This bundle retains the PixelBoard icons and dependencies. It includes Gson 2.14.0 under [Apache-2.0](LICENSES/Gson-2.14.0.txt). The bundle is for local evaluation. The source repository includes the TembrBoard changes and instructions to obtain the exact upstream inputs.

The build uses [Rust](https://rust-lang.org/policies/licenses/) and the Android NDK. Runtime and toolchain notices are collected from the installed distributions for review. Their inclusion does not imply that every tool or component is linked into the library.

Morphe Desktop v1.16.0 and dexlib2 are build tools. See the [Morphe notices](https://github.com/MorpheApp/morphe-desktop/blob/v1.16.0/NOTICE). The source package does not redistribute the toolchain, patch bundles or Google application.

## Independent project

TembrBoard is independent of Google LLC, the PixelBoard maintainers, TinyASR, Telegram and Silero. Names identify the respective projects and features. No endorsement is claimed. Gboard, Google, Android and Gemini are trademarks of Google LLC. No third-party trademark rights are granted. Review applicable permissions and corresponding-source obligations before distributing any built files.
