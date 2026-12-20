package dev.modding.legacyconnector.loader.audit;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.shim.ShimLiveness;

/** The liveness index of the running build: its bytes (read at start, cheap) and its digest; parsed only when an audit actually has to run. */
public final class LivenessSource {
    private final byte[] data;
    private final String digest;
    private ShimLiveness parsed;

    private LivenessSource(byte[] data) {
        this.data = data;
        String d = "none";
        if (data != null) {
            try {
                d = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).substring(0, 16);
            } catch (java.security.NoSuchAlgorithmException e) {
                d = "len" + data.length;
            }
        }
        this.digest = d;
    }

    /** {@code override}: a shim index file whose sibling {@code shim-liveness.txt} is used first (development runs). */
    public static LivenessSource load(Path runtimeJar, String shimIndexOverride) {
        byte[] data = null;
        try {
            if (shimIndexOverride != null) {
                Path side = Path.of(shimIndexOverride).resolveSibling("shim-liveness.txt");
                if (Files.isRegularFile(side)) data = Files.readAllBytes(side);
            }
            if (data == null && runtimeJar != null) {
                try (ZipFile zip = new ZipFile(runtimeJar.toFile())) {
                    ZipEntry e = zip.getEntry(ShimLiveness.RESOURCE);
                    if (e != null) try (InputStream in = zip.getInputStream(e)) {
                        data = in.readAllBytes();
                    }
                }
            }
            if (data == null) {
                try (InputStream in = LivenessSource.class.getClassLoader().getResourceAsStream(ShimLiveness.RESOURCE)) {
                    if (in != null) data = in.readAllBytes();
                }
            }
        } catch (IOException | RuntimeException e) {
            data = null;
        }
        return new LivenessSource(data);
    }

    public static LivenessSource of(byte[] data) {
        return new LivenessSource(data);
    }

    public boolean available() {
        return data != null;
    }

    public String digest() {
        return digest;
    }

    public synchronized ShimLiveness get() throws IOException {
        if (parsed == null) parsed = data == null ? ShimLiveness.empty() : ShimLiveness.read(new ByteArrayInputStream(data));
        return parsed;
    }
}
