package com.devirlab.project;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** US-08: size, resolution and type limits of a cover image, and what happens to its file. */
class CoverImageStorageTest {

    @TempDir Path directory;
    private CoverImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new CoverImageStorage(directory);
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static byte[] image(String format) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    private static MultipartFile file(byte[] content) {
        return new MockMultipartFile("cover", "kapak.png", "image/png", content);
    }

    /** A real PNG whose header says it is this large; the pixels themselves are not needed for the check. */
    private static byte[] pngOfSize(int width, int height) throws IOException {
        byte[] png = image("png");
        ByteBuffer.wrap(png).putInt(16, width).putInt(20, height);
        CRC32 checksum = new CRC32();
        checksum.update(png, 12, 17);
        ByteBuffer.wrap(png).putInt(29, (int) checksum.getValue());
        return png;
    }

    private boolean stored(String url) {
        return Files.exists(directory.resolve(url.substring(CoverImageStorage.URL_PREFIX.length())));
    }

    @ParameterizedTest
    @CsvSource({"-1, true", "0, true", "1, false"})
    void fileSizeLimit(int difference, boolean valid) throws IOException {
        byte[] content = Arrays.copyOf(image("png"), (int) CoverImageStorage.MAX_BYTES + difference);
        assertThat(storage.problem(file(content)).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource({"10000, 5000, true", "10000, 5001, false"})
    void resolutionLimit(int width, int height, boolean valid) throws IOException {
        assertThat(storage.problem(file(pngOfSize(width, height))).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource({"png, true", "jpg, true", "gif, false", "bmp, false"})
    void onlyJpgAndPngAreAccepted(String format, boolean valid) throws IOException {
        assertThat(storage.problem(file(image(format))).isEmpty()).isEqualTo(valid);
    }

    @Test
    void unreadableFileIsAProblemAndIsNotStored() throws IOException {
        MultipartFile broken = mock(MultipartFile.class);
        when(broken.getInputStream()).thenThrow(new IOException("connection lost"));
        assertThat(storage.problem(broken)).isPresent();
        assertThatThrownBy(() -> storage.store(broken)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void storedFileIsRemovedOnlyWhenTheSaveIsRolledBack() throws IOException {
        String url = storage.store(file(image("jpg")));
        assertThat(url).startsWith("/covers/").endsWith(".jpg");
        TransactionSynchronization save = TransactionSynchronizationManager.getSynchronizations().get(0);

        save.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        assertThat(stored(url)).isTrue();
        save.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        assertThat(stored(url)).isFalse();
    }

    @Test
    void replacedFileIsRemovedAfterTheCommit() throws IOException {
        String url = storage.store(file(image("png")));
        storage.deleteAfterCommit(url);
        assertThat(stored(url)).isTrue();
        TransactionSynchronizationManager.getSynchronizations().get(1).afterCommit();
        assertThat(stored(url)).isFalse();
    }

    @Test
    void addressesOutsideTheCoverFolderAreNeverDeleted() {
        storage.deleteAfterCommit(null);
        storage.deleteAfterCommit("https://example.org/cover.jpg");
        assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
    }
}
