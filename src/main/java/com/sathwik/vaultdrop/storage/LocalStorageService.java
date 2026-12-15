package com.sathwik.vaultdrop.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Local filesystem implementation of StorageService using UUID keys and path-traversal checks.
 */
@Service
public class LocalStorageService implements StorageService {

    private final Path rootDir;

    public LocalStorageService(@Value("${vaultdrop.storage.dir:./vaultdrop-storage}") String storageDir) {
        this.rootDir = Paths.get(storageDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootDir);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize storage directory: " + this.rootDir, e);
        }
    }

    @Override
    public String store(InputStream content, String originalFilename) {
        String safeKey = UUID.randomUUID().toString();
        Path target = resolveSafe(safeKey);
        try {
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
            return safeKey;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store file", e);
        }
    }

    @Override
    public byte[] load(String storageKey) {
        Path target = resolveSafe(storageKey);
        if (!Files.exists(target)) {
            throw new IllegalStateException("Stored file missing for key: " + storageKey);
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read stored file", e);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Path target = resolveSafe(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to delete stored file", e);
        }
    }

    private Path resolveSafe(String key) {
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new SecurityException("Invalid storage key path");
        }
        return resolved;
    }
}
