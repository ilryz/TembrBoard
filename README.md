<h1 align="center">TembrBoard</h1>
<p align="center"><strong>Dictate on your phone. Watch the words change as you speak.</strong></p>
<p align="center">
  <a href="README.ru.md">Русский</a> ·
  <a href="#installation">Installation</a> ·
  <a href="BUILD.md">Build the patch</a> ·
  <a href="DEPENDENCIES.md">Credits</a> ·
  <a href="#legal-disclaimer">Legal Disclaimer</a>
</p>

https://github.com/user-attachments/assets/dde740e5-00ab-4d23-b570-41b163a556f8

<p align="center"><sub>Live dictation on a Pixel 10 Pro · 26 seconds · English audio</sub></p>

TembrBoard is an independent fork of the [PixelBoard 1.4.1](https://github.com/Akshayykadam/PixelBoard/tree/1.4.1) patches. It adds [TinyASR](https://github.com/dkaraush/tinyasr) to the keyboard’s microphone button. Speech recognition runs on the phone and updates the current phrase directly in your text field.

**One tap starts TinyASR.** Switch to Rambler or standard Google voice typing in settings whenever you like. You can keep your current keyboard installed.

## What changes

<p align="center">
  <img src="docs/media/english-dictating.png" width="640" alt="Echo in a dark theme. The fold control is on the left and the stop button on the right.">
  <br>
  <sub>Echo toolbar preview · Android ARM64 · Morphe Manager · 1.4.1-tb9.1</sub>
</p>

| While you dictate | What happens |
| --- | --- |
| Say a few more words | The recognizer can revise the unfinished phrase as it gets more context. |
| Change keyboard layout | The next recording uses that layout’s language for both recognition and the Echo controls. |
| Fold the keyboard | The keys slide away. Echo stays visible so you can keep talking or stop. |
| Tap the square | The panel closes while the last audio is processed. Russian dictation drops the automatic closing period and suppresses pause ellipses. |

**English, Russian and Ukrainian** come in the local build. The [language catalogue](tools/tinyasr/java/ModelCatalog.java) maps 73 base language codes to 37 packs. For another supported layout, accept the download prompt once, wait for the model, then tap the microphone again. On a multilingual layout, the primary language wins.

## Installation

> [!IMPORTANT]
> This is a source release. Build the `.mpp` once on Linux or WSL, then apply it on the phone. The repository does not include Gboard, a ready-to-install keyboard APK or signing keys.

| You need | Tested input |
| --- | --- |
| Phone | ARM64 Android device. The native runtime targets Android 10 or later. |
| Manager | [Morphe Manager 2.11.0](https://github.com/MorpheApp/morphe-manager/releases/tag/v2.11.0) with Patcher 2.9.0 |
| Original Gboard | Single APK, `18.8.3.1022711984-release-arm64-v8a`, version code `176125038`. Supply a copy you have permission to modify. |
| Patch | [Build TembrBoard](BUILD.md) and copy `TembrBoard-1.4.1-tb9.1.mpp` to the phone. Leave it packed. |

1. **Import.** In Manager, open **Patch sources → Add patch source → Local → Select patch source files**. Choose the `.mpp` and enable **Gboard** if prompted.
2. **Choose the original APK.** Open **Gboard → Select APK → Storage** and pick the original file. Start from an unmodified copy each time.
3. **Apply one patch.** Select **TembrBoard** alone. The required PixelBoard patches are already included. Tap **Patch**, review the result and tap **Install**. Keep the Manager signing key for future updates.
4. **Enable the keyboard.** In Android settings, open **System → Keyboard → On-screen keyboard**, enable **TembrBoard** and switch to it in a text field. Menu names vary by device.
5. **Try it.** Open a blank note, choose English and tap the microphone. Grant microphone access while using the app. Say “Let’s meet after lunch” and tap the square. Switch to another bundled layout to check the Echo labels.

### Switch engines

Open the keyboard’s **Settings → Voice typing → Dictation type**. In the PixelBoard settings screen, look for **Dictation type** under advanced settings.

| Engine | Behavior |
| --- | --- |
| **TinyASR** · default | Local streaming recognition and Echo. Works offline once the pack is installed. |
| **Rambler** | PixelBoard’s Google dictation mode. Service, device and language availability can vary. |
| **Standard** | Google’s regular voice input. Its own settings apply. |

### Privacy

The TinyASR path processes speech locally. Downloading an extra pack contacts GitHub’s file servers after you confirm. The server sees a network request, including the requested model and IP address. This download does not send audio or typed text. Other keyboard features and Google voice modes can use the network. The app you dictate into receives the text, including live edits. Choose a keyboard and patch source you trust.

## Updates and troubleshooting

<details>
<summary><b>Manager cannot find the patch or rejects the input</b></summary>

Verify the full Gboard version and ARM64 architecture. Import the `.mpp` as a local source, then select the `.apk` as input. Use the single original APK. Split APKs and APKM packages have not been tested. Disable other Gboard patch sources for this run.
</details>

<details>
<summary><b>The microphone starts Google voice typing or uses the wrong language</b></summary>

Confirm **TembrBoard** is the active keyboard and **TinyASR** is selected. Check microphone permission and use a normal text field. Stop recording before changing layouts. If a pack is missing, allow its download and tap the microphone again. Unsupported layouts do not start a TinyASR session.
</details>

<details>
<summary><b>How do I update or switch back?</b></summary>

The Manager build installs as `com.tembrboard.android.ime` alongside Gboard. Rebuild the patch from the updated source, apply it to a compatible stock APK and use the same local signing key. An incompatible signature can prevent an in-place update. Switch to another enabled keyboard before removing TembrBoard. Uninstalling clears its local settings and downloaded models.
</details>

## Development and testing

[Build and test guide](BUILD.md) · [Android runtime](tools/tinyasr/java) · [Morphe integration](tools/tinyasr/morphe) · [Verification report](tests/manager-2.11.0.txt)

The host suite covers language selection, live editing, punctuation, audio buffering and Echo. Manager’s JVM host applied the patch to the target APK. The result passed class, payload, package and alignment checks. **The Android import and installation flow still needs a device test.** Timing and recognition quality depend on the phone, language and input field.

For a bug report, include the Android, Gboard and Manager versions, selected engine, layout and reproduction steps. Use a made-up sentence. Keep recordings, private text, APKs and keys out of issues.

## License and credits

The TembrBoard integration is released under the [GNU GPL version 3 or later](LICENSE) (`GPL-3.0-or-later`). Third-party components retain their own licenses.

Thanks to **Jason Wu**, **Akshay Kadam** and the PixelBoard contributors for the patch framework, **Dmytro Karaush** and the TinyASR contributors for speech recognition, **Silero Team** for voice activity detection and the **Morphe** community for the patching tools.

[Dependency versions and licenses](DEPENDENCIES.md) · [Attribution and modifications](tools/tinyasr/NOTICE.md) · [Third-party license texts](tools/tinyasr/LICENSES)

## Legal Disclaimer

TembrBoard is an independent community project. It has no affiliation with or endorsement from Google LLC, Alphabet, the PixelBoard maintainers, TinyASR, Telegram or Morphe. Names such as Google, Gboard, Android and Gemini identify compatible software and belong to their respective owners.

This license covers the TembrBoard code. It grants no rights to Google software, trademarks or services. Use only software you are entitled to modify. Review the [Google Terms](https://policies.google.com/terms), [Google Play Terms](https://play.google.com/intl/en_us/about/play-terms/) where applicable, the [PixelBoard disclaimer](https://github.com/Akshayykadam/PixelBoard/blob/1.4.1/README.md#legal-disclaimer) and local law before use or redistribution. Building a patch locally does not grant permission to redistribute a modified APK.

The software is provided without warranty to the extent permitted by law. See [GPL sections 15 and 16](LICENSE) for warranty and liability terms.
