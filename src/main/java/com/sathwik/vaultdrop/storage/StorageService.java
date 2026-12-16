package com.sathwik.vaultdrop.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;

/**
 * Storage abstraction so local disk storage can be swapped with cloud object storage
 * without changing service-layer business logic.
 */
public interface StorageService {
    String store(InputStream content, String originalFilename);
    Resource loadAsResource(String storageKey);
    void delete(String storageKey);
}
