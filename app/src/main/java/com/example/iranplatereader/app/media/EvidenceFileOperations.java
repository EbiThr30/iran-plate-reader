package com.example.iranplatereader.app.media;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;

/** File-only helpers. The caller serializes all evidence writes and temporary cleanup. */
final class EvidenceFileOperations {
    private static final Pattern PENDING = Pattern.compile("pending--?[0-9]+\\.jpg\\.tmp");

    private EvidenceFileOperations() {}

    static int removeAbandonedTemps(Path directory) throws IOException {
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) return 0;
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Invalid private evidence directory");
        }
        int removed = 0;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory, "pending-*.jpg.tmp")) {
            for (Path entry : entries) {
                if (PENDING.matcher(entry.getFileName().toString()).matches()
                        && Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)
                        && Files.deleteIfExists(entry)) {
                    removed++;
                }
            }
        }
        return removed;
    }

    /** Caller holds the sole-process writer mutex; never replace any existing evidence path. */
    static void publishAtomically(Path temporary, Path target) throws IOException {
        Path directory = temporary.toAbsolutePath().normalize().getParent();
        if (!directory.equals(target.toAbsolutePath().normalize().getParent())
                || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(temporary, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Invalid private evidence publication");
        }
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException("Evidence ID already exists");
        }
        // Same-directory atomic rename; do not silently fall back if it is unsupported.
        Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
    }
}
