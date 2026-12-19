# Source this file with the PixelBoard checkout as ROOT. These sources belong
# to the base APK, so only compile against them. Do not copy them into our dex.
EXT="$ROOT/pixelboard-patches/extensions/extension/src/main/java/com/akshaykadam/pixelboard/extension"
EXT_API=(
  "$EXT"/keyboard/KeyboardThemeColors.java
  "$EXT"/settings/{GboardPatchesSettings,GboardPatchesSettingsContract,GboardSettingsLocaleManager}.java
  "$EXT"/advancedvoice/{GboardAdvancedVoiceSettings,GboardAdvancedVoice1803RuntimeSettings,GboardVoiceInputMode}.java
  "$EXT"/rambler/{GboardRamblerSettings,GboardRambler1803OfficialSelectionRuntime}.java
)
