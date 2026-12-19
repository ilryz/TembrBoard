package local.pixelboard.asr;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.HttpsURLConnection;

/** Called by the explicit download action only. No editor, audio or IME state here. */
final class ModelStore {
    private static final long MAX_MODEL = 64L * 1024 * 1024;
    private static final String SOURCE = "https://raw.githubusercontent.com/dkaraush/tinyasr/"
            + ModelCatalog.REVISION + "/models/";

    static File file(File privateDir, ModelCatalog.Pack pack) {
        return new File(privateDir, "tinyasr-" + ModelCatalog.REVISION.substring(0, 7) + "-" + pack.name + ".tzf");
    }

    static void download(File privateDir, ModelCatalog.Pack pack) throws IOException {
        if (pack.bundled() || file(privateDir, pack).isFile()) return;
        HttpsURLConnection http = (HttpsURLConnection)new URL(SOURCE + pack.name + ".tzf.gz").openConnection();
        try {
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(15_000);
            http.setReadTimeout(30_000);
            http.setRequestProperty("Accept-Encoding", "identity");
            if (http.getResponseCode() != 200) throw new IOException("model HTTP status");
            long length = http.getContentLengthLong();
            if (length != -1 && length != pack.bytes) throw new IOException("model content length");
            try (InputStream in = new BufferedInputStream(http.getInputStream())) {
                install(privateDir, pack, in);
            }
        } finally {
            http.disconnect();
        }
    }

    // One writer per installation. Verify the pinned Git object BEFORE opening gzip.
    // The compressed package is temporary, the final uncompressed model is reusable.
    static void install(File privateDir, ModelCatalog.Pack pack, InputStream in) throws IOException {
        File target = file(privateDir, pack);
        File zipped = new File(privateDir, "tinyasr-download.gz.part");
        File unpacked = new File(privateDir, "tinyasr-download.tzf.part");
        byte[] buffer = new byte[65536];
        try {
            MessageDigest git = MessageDigest.getInstance("SHA-1");
            git.update(("blob " + pack.bytes + "\0").getBytes(StandardCharsets.US_ASCII));
            int total = 0;
            long started = System.nanoTime();
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(zipped))) {
                for (int n; (n = in.read(buffer)) != -1;) {
                    total += n;
                    if (total > pack.bytes || System.nanoTime() - started > 300_000_000_000L)
                        throw new IOException("model download limit");
                    git.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
            }
            if (total != pack.bytes || !pack.blob.equals(hex(git.digest()))) throw new IOException("model integrity");
            try (InputStream gzip = new GZIPInputStream(new FileInputStream(zipped), buffer.length);
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(unpacked))) {
                total = 0;
                for (int n; (n = gzip.read(buffer)) != -1;) {
                    total += n;
                    if (total > MAX_MODEL) throw new IOException("model extraction limit");
                    out.write(buffer, 0, n);
                }
            }
            if (total == 0 || !unpacked.renameTo(target)) throw new IOException("model installation");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        } finally {
            zipped.delete();
            unpacked.delete();
        }
    }

    private static String hex(byte[] value) {
        StringBuilder text = new StringBuilder();
        for (byte b : value) {
            text.append(Character.forDigit((b & 255) >>> 4, 16));
            text.append(Character.forDigit(b & 15, 16));
        }
        return text.toString();
    }
}
