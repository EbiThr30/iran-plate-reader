package com.example.iranplatereader.app.media;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

public class EvidenceFileOperationsTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void sweepsOnlyKnownIncompleteTempFiles() throws IOException {
        Path dir = folder.newFolder().toPath();
        Path pending = Files.write(dir.resolve("pending-123456789.jpg.tmp"), new byte[]{1});
        Path oldStyle = Files.write(dir.resolve("pending--123456789.jpg.tmp"), new byte[]{2});
        Path published = Files.write(dir.resolve("00000000-0000-0000-0000-000000000001.jpg"), new byte[]{3});
        Path unknown = Files.write(dir.resolve("pending-not-generated.jpg.tmp"), new byte[]{4});
        Path dirNamedPending = Files.createDirectory(dir.resolve("pending-99999.jpg.tmp"));
        Path unrelated = Files.write(dir.resolve("notes.tmp"), new byte[]{5});

        assertEquals(2, EvidenceFileOperations.removeAbandonedTemps(dir));
        assertFalse(Files.exists(pending));
        assertFalse(Files.exists(oldStyle));
        assertArrayEquals(new byte[]{3}, Files.readAllBytes(published));
        assertArrayEquals(new byte[]{4}, Files.readAllBytes(unknown));
        assertArrayEquals(new byte[]{5}, Files.readAllBytes(unrelated));
        assertTrue(Files.isDirectory(dirNamedPending));
        assertEquals(0, EvidenceFileOperations.removeAbandonedTemps(dir));
    }

    @Test public void publicationIsNonReplacingAndConsumesTemp() throws IOException {
        Path dir = folder.newFolder().toPath();
        Path temp = Files.write(dir.resolve("pending-123456789.jpg.tmp"), new byte[]{1, 2, 3});
        Path target = dir.resolve("00000000-0000-0000-0000-000000000001.jpg");
        EvidenceFileOperations.publishAtomically(temp, target);
        assertFalse(Files.exists(temp));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(target));

        Files.write(temp, new byte[]{4, 5, 6});
        assertThrows(FileAlreadyExistsException.class,
                () -> EvidenceFileOperations.publishAtomically(temp, target));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(target));
        assertArrayEquals(new byte[]{4, 5, 6}, Files.readAllBytes(temp));
    }

    @Test public void publicationFailsClosedAcrossDirectories() throws IOException {
        Path sourceDir = folder.newFolder().toPath();
        Path otherDir = folder.newFolder().toPath();
        Path temp = Files.write(sourceDir.resolve("pending-123456789.jpg.tmp"), new byte[]{1});
        Path target = otherDir.resolve("00000000-0000-0000-0000-000000000001.jpg");
        assertThrows(IOException.class, () -> EvidenceFileOperations.publishAtomically(temp, target));
        assertTrue(Files.exists(temp));
        assertFalse(Files.exists(target));
    }
}
