package local.pixelboard.asr;

import java.nio.charset.StandardCharsets;

final class Engine {
    static { System.loadLibrary("pbtiny"); }

    // The loader owns model lifetime. A single ASR worker owns all sessions.
    static native long load(String path, String vad);
    static native long start(long models, String language);
    static native byte[] read(long session, short[] samples, int length);
    static native void end(long session);
    static native void unload(long models);

    static String events(long session, short[] samples, int count) {
        byte[] bytes = read(session, samples, count);
        if (bytes == null) throw new IllegalStateException("ASR result unavailable");
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
