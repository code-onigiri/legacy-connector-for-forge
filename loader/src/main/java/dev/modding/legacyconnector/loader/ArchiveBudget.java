package dev.modding.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Unpacks entries of one archive with a limit per entry and for the archive as a whole, counted on the bytes that really come out (the sizes an archive
 * states are not trusted). The largest real mod jar seen is about 390 MB (Pixelmon 1.12.2), and that is a whole mod: an inner jar may be 1 GiB and
 * everything unpacked from one archive 2 GiB.
 */
final class ArchiveBudget {
    static final long MAX_ENTRY = 1L << 30;
    static final long MAX_ARCHIVE = 2L << 30;

    /** An entry or an archive is larger than the limit. */
    static final class LimitException extends IOException {
        LimitException(String message) {
            super(message);
        }
    }

    private final long maxEntry;
    private final long maxArchive;
    private long total;

    ArchiveBudget() {
        this(MAX_ENTRY, MAX_ARCHIVE);
    }

    ArchiveBudget(long maxEntry, long maxArchive) {
        this.maxEntry = maxEntry;
        this.maxArchive = maxArchive;
    }

    /** Copies one entry to all of {@code outs}; stops with a {@link LimitException} as soon as a limit is passed. */
    long copy(InputStream in, OutputStream... outs) throws IOException {
        byte[] buffer = new byte[1 << 16];
        long entry = 0;
        for (int n; (n = in.read(buffer)) >= 0; ) {
            entry += n;
            total += n;
            if (entry > maxEntry) throw new LimitException("an entry unpacks to more than " + maxEntry + " bytes");
            if (total > maxArchive) throw new LimitException("the archive unpacks to more than " + maxArchive + " bytes");
            for (OutputStream out : outs) out.write(buffer, 0, n);
        }
        return entry;
    }

    /** Copies one entry to {@code target}: written under a temporary name in the same folder and moved, so a half-written file never has the name. */
    void copyTo(InputStream in, Path target) throws IOException {
        Path tmp = Files.createTempFile(target.toAbsolutePath().getParent(), "unpack-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(tmp)) {
                copy(in, out);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
