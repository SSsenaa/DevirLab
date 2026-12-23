package com.devirlab.project;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * US-08 (TASK-10): keeps the uploaded cover images as files.
 * Project.coverImageUrl holds the address of the file, e.g. /covers/(random id).png.
 */
@Component
public class CoverImageStorage {

    public static final String URL_PREFIX = "/covers/";
    static final long MAX_BYTES = 5L * 1024 * 1024;
    /** Keeps very large pictures away from the browsers that show the gallery. */
    static final long MAX_PIXELS = 50_000_000;

    private final Path directory;

    public CoverImageStorage(@Value("${devirlab.covers.directory}") Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
    }

    /** The message for the form if the file cannot be a cover image; empty if it is fine. */
    Optional<String> problem(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            return Optional.of("Görsel en fazla 5 MB olabilir.");
        }
        return extension(file) == null
                ? Optional.of("Geçerli bir JPG veya PNG görseli seç (en fazla 50 megapiksel).")
                : Optional.empty();
    }

    /** Saves the file under a new random name and returns its address. A rollback removes the file again. */
    String store(MultipartFile file) {
        String extension = extension(file);
        if (extension == null) {
            throw new IllegalArgumentException("Not a supported cover image");
        }
        String name = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(directory);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, directory.resolve(name));
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) delete(name);
            }
        });
        return URL_PREFIX + name;
    }

    /** Removes a replaced cover, but only once the project no longer points to it in the database. */
    void deleteAfterCommit(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(url.substring(URL_PREFIX.length()));
            }
        });
    }

    Resource load(String name) {
        return new FileSystemResource(directory.resolve(name));
    }

    private void delete(String name) {
        try {
            Files.deleteIfExists(directory.resolve(name));
        } catch (IOException ignored) {
            // A leftover file is harmless: it is served only while a project points to it.
        }
    }

    /** Looks at the content, not at the file name or the type sent by the browser. */
    private static String extension(MultipartFile file) {
        try (InputStream input = file.getInputStream();
             ImageInputStream image = ImageIO.createImageInputStream(input)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(image, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) return null;
                return switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "jpeg", "jpg" -> "jpg";
                    case "png" -> "png";
                    default -> null;
                };
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }
}
