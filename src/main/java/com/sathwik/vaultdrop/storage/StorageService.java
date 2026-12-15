package com.sathwik.vaultdrop.storage;

import java.io.InputStream;

/**
 * Storage abstraction so local disk storage can be swapped with cloud object storage (e.g., AWS S3)
 * without changing service-layer business logic.
 */
public interface StorageService {
    String store(InputStream content, String originalFilename);
    byte[] load(String storageKey);
    void delete(String storageKey);
}
