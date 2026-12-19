package local.pixelboard.asr;

import java.io.IOException;
import java.util.Arrays;

/**
 * One recorder, one decoder. Never block capture on the model or the final pass.
 * The bounded buffer also covers cold starts. Only the last frame may be short.
 */
final class EchoAudio {
    static final int CAPTURE_BLOCK = 320;   // 20 ms at 16 kHz
    static final int DECODE_BLOCK = 1280;   // keep the existing 80 ms ASR cadence
    private final short[] ring = new short[16000 * 8];
    private int head, size;
    private boolean closed, failed;

    synchronized boolean push(short[] source, int count) {
        if (closed) return false;
        if (count > ring.length-size) {
            end(true);
            return false;
        }
        int write = (head + size) % ring.length;
        int n = Math.min(count,ring.length-write);
        System.arraycopy(source,0,ring,write,n);
        System.arraycopy(source,n,ring,0,count-n);
        size += count;
        if (size >= DECODE_BLOCK) notifyAll();
        return true;
    }

    synchronized void end(boolean error) {
        closed = true;
        failed |= error;
        notifyAll();
    }

    synchronized void discard() {
        end(false);
        Arrays.fill(ring,(short)0);
        size = 0;
    }

    synchronized int read(short[] dst) throws InterruptedException, IOException {
        while (!closed && size < DECODE_BLOCK) wait();
        int count = Math.min(size, DECODE_BLOCK);
        if (count == 0 && failed) throw new IOException("audio input");
        int n = Math.min(count, ring.length-head);
        System.arraycopy(ring,head,dst,0,n);
        System.arraycopy(ring,0,dst,n,count-n);
        head = (head + count) % ring.length;
        size -= count;
        return count;
    }
}
