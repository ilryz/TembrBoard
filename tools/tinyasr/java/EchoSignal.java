package local.pixelboard.asr;

/** Audio worker publishes a timestamp and one level. No samples leave the recording loop. */
final class EchoSignal {
    private volatile long sample;
    private long lastFrame, lastSpeech = -1000;
    private float envelope;

    static int amplitude(short[] pcm, int count) {
        if (count < 2) return 0;
        long sum = 0, squares = 0;
        for (int i = 0; i < count; ++i) {
            int x = pcm[i];
            sum += x;
            squares += x * x;
        }
        double mean = (double)sum / count;
        double power = (double)squares / count - mean * mean;
        if (power < 4096) return 0;
        // Map -54 .. -12 dBFS to 0 .. 255, excluding any DC offset.
        double db = 10 * Math.log10(power / 1073741824d);
        return (int)Math.round(255 * Math.max(0, Math.min(1, (db + 54) / 42)));
    }

    void accept(short[] pcm, int count, long now) {
        sample = (now << 8) | amplitude(pcm, count);
    }

    float step(long now) {
        long s = sample;
        long dt = lastFrame == 0 ? 32 : Math.max(0, Math.min(250, now - lastFrame));
        lastFrame = now;
        float target = now - (s >>> 8) > 200 ? 0f : (s & 255) / 255f;
        envelope += (target - envelope) * (1f - (float)Math.exp(-dt / (target > envelope ? 48d : 190d)));
        if (target > .20f) lastSpeech = now;
        return envelope;
    }

    boolean speaking(long now) { return now - lastSpeech < 370; }

    // An ordinary extension, punctuation pass, or commit of the same words is not a correction.
    static boolean revised(String old, String next) {
        int i = 0, j = 0;
        while (true) {
            while (i < old.length() && !Character.isLetterOrDigit(old.charAt(i))) i++;
            while (j < next.length() && !Character.isLetterOrDigit(next.charAt(j))) j++;
            if (i == old.length() || j == next.length()) return false;
            if (Character.toLowerCase(old.charAt(i++)) != Character.toLowerCase(next.charAt(j++))) return true;
        }
    }
}
