// SPDX-License-Identifier: GPL-3.0-or-later
// TembrBoard integration for PixelBoard 1.4.1, 2026-12-19.
package com.akshaykadam.pixelboard.patches.gboard.registry;

import app.morphe.patcher.PackageMetadata;
import app.morphe.patcher.patch.*;
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass;
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.akshaykadam.pixelboard.patches.shared.Constants;
import java.io.*;
import java.util.*;
import java.security.*;
import kotlin.Unit;

public final class TembrBoard {
    private static final String VERSION = "18.8.3.1022711984-release-arm64-v8a";
    private static final String ID = "com.google.android.inputmethod.latin";
    private static final String INDEX = "tembr/contents.txt";

    private static Compatibility compatibility() {
        Compatibility base = Constants.INSTANCE.getCOMPATIBILITY_GBOARD();
        for (AppTarget target : base.getTargets()) {
            if (VERSION.equals(target.getVersion())) {
                if (!ID.equals(base.getPackageName())) throw new IllegalStateException("Unexpected base");
                return new Compatibility(ID, base.getName(), base.getDescription(), base.getApkFileType(),
                        base.getAppIconColor(), base.getSignatures(), Collections.singletonList(target));
            }
        }
        throw new IllegalStateException("Missing PixelBoard 1.4.1 ARM64 target");
    }

    private static void guard(PackageMetadata info) {
        if (!ID.equals(info.getPackageName()) || !VERSION.equals(info.getVersionName()))
            throw new IllegalArgumentException("Select the original Gboard " + VERSION);
    }

    private static InputStream resource(String path) {
        InputStream input = TembrBoard.class.getClassLoader().getResourceAsStream(path);
        if (input == null) throw new IllegalStateException("Missing MPP entry " + path);
        return input;
    }

    // Only the assets generated for the voice module are copied. Stream model data
    // directly to the patch workspace to keep memory bounded on phones.
    private static void payload(ResourcePatchContext context) {
        guard(context.getPackageMetadata());
        Set<String> seen = new HashSet<>();
        byte[] buffer = new byte[65536];
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource(INDEX), "UTF-8"))) {
            for (String line; (line = reader.readLine()) != null;) {
                String[] parts = line.split(" ", 2);
                String path = parts[1];
                if ((!path.startsWith("assets/tinyasr/") && !path.startsWith("assets/tembrboard/")
                        && !path.equals("lib/arm64-v8a/libpbtiny.so")) || path.contains("..")
                        || path.indexOf('\\') >= 0 || !seen.add(path))
                    throw new IOException("Unexpected payload entry: " + path);
                File destination = context.get(path, false);
                if (destination.exists()) throw new IOException("Existing entry: " + path);
                File folder = destination.getParentFile();
                if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory())
                    throw new IOException("Cannot create " + folder);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream input = resource("tembr/payload/" + path);
                     FileOutputStream out = new FileOutputStream(destination)) {
                    for (int n; (n = input.read(buffer)) != -1;) {
                        out.write(buffer,0,n);
                        digest.update(buffer,0,n);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte b : digest.digest()) hex.append(Integer.toHexString((b & 255) + 256).substring(1));
                if (!hex.toString().equals(parts[0])) throw new IOException("Damaged MPP entry " + path);
            }
            if (!seen.containsAll(Arrays.asList("lib/arm64-v8a/libpbtiny.so",
                    "assets/tinyasr/en-ru-uk.tzf.gz", "assets/tinyasr/silero_vad.onnx.gz",
                    "assets/tembrboard/LICENSES/Silero-VAD-MIT.txt", "assets/tembrboard/NOTICE.md")))
                throw new IOException("Incomplete TembrBoard package");
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException("TembrBoard resource patch failed", e);
        }
    }

    private static void rewrite(BytecodePatchContext context, String type) {
        MutableClass owner = context.mutableClassDefBy(type);
        boolean ime = type.equals(Hook.OWNER);
        if (ime && !Hook.IME.equals(owner.getSuperclass())) throw new IllegalStateException("Wrong IME base");
        for (MutableMethod original : new ArrayList<>(owner.getMethods())) {
            Method result = ime ? Hook.edit(original) : VoiceHooks.edit(original);
            if (result == original) continue;
            MutableMethod replacement = new MutableMethod(result);
            // Morphe caches both the combined collection and the direct/virtual views.
            Set<MutableMethod> direct = owner.getDirectMethods(), virtual = owner.getVirtualMethods();
            Set<MutableMethod> subset = direct.contains(original) ? direct : virtual;
            if (!subset.remove(original) || !owner.getMethods().remove(original))
                throw new IllegalStateException("Missing method " + original);
            subset.add(replacement);
            owner.getMethods().add(replacement);
        }
    }

    private static synchronized void inject(BytecodePatchContext context) {
        guard(context.getPackageMetadata());
        Hook.found.clear();
        VoiceHooks.reset();
        Set<String> verified = new HashSet<>();
        for (String type : Hook.languageMethods.keySet()) Hook.checkLanguage(context.classDefBy(type), verified);
        if (!verified.equals(Hook.languageMethods.keySet())) throw new IllegalStateException("Language API changed");
        ClassDef themes = context.classDefBy(Hook.THEME);
        Set<String> missing = new HashSet<>(Arrays.asList("extractKeyboardBackgroundColor(Landroid/view/View;)I",
              "extractKeyFillColor(Landroid/view/View;I)I", "extractForegroundColor(Landroid/view/View;)I"));
        for (Method method : themes.getMethods()) if ((method.getAccessFlags() & 9)==9)
            missing.remove(VoiceHooks.signature(method));
        if (!missing.isEmpty()) throw new IllegalStateException("Missing theme methods " + missing);
        for (String type : VoiceHooks.dependencies.keySet()) VoiceHooks.check(context.classDefBy(type));
        rewrite(context, Hook.OWNER);
        for (String type : VoiceHooks.hosts) rewrite(context, type);
        VoiceHooks.verify();
        if (!Hook.found.equals(Hook.targets)) throw new IllegalStateException("IME entry points changed");
    }

    private static final BytecodePatch VOICE = PatchKt.bytecodePatch(null,
            "TembrBoard dictation runtime", true, builder -> {
        builder.dependsOn(GboardPatchRegistryKt.getGboardPackageRenamePatch(),
                GboardPatchRegistryKt.getGboardAdvancedVoiceTypingPatch(),
                GboardPatchRegistryKt.getGboardAiWritingToolsPatch());
        builder.extendWith(() -> resource("extensions/tembrboard.rve"));
        builder.execute(context -> { inject(context); return Unit.INSTANCE; });
        return Unit.INSTANCE;
    });

    private static final ResourcePatch PATCH = PatchKt.resourcePatch("TembrBoard",
            "On-device TinyASR, live corrections, Echo and selectable Rambler or standard dictation. ARM64 only.",
            true, builder -> {
        builder.compatibleWith(compatibility());
        builder.dependsOn(VOICE);
        builder.execute(context -> { payload(context); return Unit.INSTANCE; });
        return Unit.INSTANCE;
    });

    public static ResourcePatch getTembrBoardPatch() { return PATCH; }
}
