package com.sathwik.vaultdrop.service;

import com.sathwik.vaultdrop.dto.VaultDtos.*;
import com.sathwik.vaultdrop.entity.VaultItemEntity;
import com.sathwik.vaultdrop.entity.VaultItemEntity.ItemType;
import com.sathwik.vaultdrop.exception.ApiException;
import com.sathwik.vaultdrop.repository.VaultItemRepository;
import com.sathwik.vaultdrop.storage.StorageService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;

@Service
public class VaultService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final VaultItemRepository vaultItemRepository;
    private final StorageService storageService;
    private final PasswordEncoder passwordEncoder;

    public VaultService(
            VaultItemRepository vaultItemRepository,
            StorageService storageService,
            PasswordEncoder passwordEncoder) {
        this.vaultItemRepository = vaultItemRepository;
        this.storageService = storageService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public VaultItemResponse uploadFile(
            MultipartFile file,
            int expiryMinutes,
            int maxDownloads,
            String accessPassword) {

        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file cannot be empty");
        }
        validateLimits(expiryMinutes, maxDownloads);

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file.bin";
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";

        String storageKey;
        try {
            storageKey = storageService.store(file.getInputStream(), originalName);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read uploaded file");
        }

        VaultItemEntity item = new VaultItemEntity();
        item.setShareToken(generateShareToken());
        item.setItemType(ItemType.FILE);
        item.setOriginalName(originalName);
        item.setContentType(contentType);
        item.setFileSize(file.getSize());
        item.setStorageKey(storageKey);
        item.setExpiresAt(Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES));
        item.setMaxDownloads(maxDownloads);
        if (accessPassword != null && !accessPassword.isBlank()) {
            item.setPasswordHash(passwordEncoder.encode(accessPassword));
        }

        vaultItemRepository.save(item);
        return VaultItemResponse.from(item, Instant.now());
    }

    @Transactional
    public VaultItemResponse createSnippet(CreateSnippetRequest req) {
        validateLimits(req.expiryMinutes(), req.maxDownloads());

        VaultItemEntity item = new VaultItemEntity();
        item.setShareToken(generateShareToken());
        item.setItemType(ItemType.SNIPPET);
        item.setOriginalName(req.title().trim());
        item.setContentType("text/plain; charset=utf-8");
        item.setFileSize(req.content().getBytes(StandardCharsets.UTF_8).length);
        item.setSnippetText(req.content());
        item.setExpiresAt(Instant.now().plus(req.expiryMinutes(), ChronoUnit.MINUTES));
        item.setMaxDownloads(req.maxDownloads());
        if (req.accessPassword() != null && !req.accessPassword().isBlank()) {
            item.setPasswordHash(passwordEncoder.encode(req.accessPassword()));
        }

        vaultItemRepository.save(item);
        return VaultItemResponse.from(item, Instant.now());
    }

    @Transactional(readOnly = true)
    public VaultItemResponse getInfo(String shareToken) {
        VaultItemEntity item = vaultItemRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Share link not found"));
        return VaultItemResponse.from(item, Instant.now());
    }

    @Transactional
    public DownloadedPayload consumeAndDownload(String shareToken, String accessPassword) {
        Instant now = Instant.now();
        VaultItemEntity item = vaultItemRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Share link not found"));

        if (item.isExpired(now)) {
            throw new ApiException(HttpStatus.GONE, "This link has expired or reached its download limit");
        }

        if (item.isPasswordProtected()) {
            if (accessPassword == null || !passwordEncoder.matches(accessPassword, item.getPasswordHash())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Invalid or missing link password");
            }
        }

        int updated = vaultItemRepository.incrementDownloadCountIfAllowed(shareToken, now);
        if (updated == 0) {
            throw new ApiException(HttpStatus.GONE, "This link has expired or reached its download limit");
        }

        if (item.getItemType() == ItemType.SNIPPET) {
            return new DownloadedPayload(
                    item.getOriginalName(),
                    item.getContentType(),
                    item.getItemType().name(),
                    item.getFileSize(),
                    null,
                    item.getSnippetText()
            );
        }

        return new DownloadedPayload(
                item.getOriginalName(),
                item.getContentType(),
                item.getItemType().name(),
                item.getFileSize(),
                storageService.loadAsResource(item.getStorageKey()),
                null
        );
    }

    @Transactional
    public int cleanupExpiredItems() {
        List<VaultItemEntity> expired = vaultItemRepository.findByExpiresAtBefore(Instant.now());
        for (VaultItemEntity item : expired) {
            if (item.getItemType() == ItemType.FILE) {
                storageService.delete(item.getStorageKey());
            }
            vaultItemRepository.delete(item);
        }
        return expired.size();
    }

    private void validateLimits(int expiryMinutes, int maxDownloads) {
        if (expiryMinutes < 1 || expiryMinutes > 10080) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Expiry must be between 1 and 10080 minutes");
        }
        if (maxDownloads < 1 || maxDownloads > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Max downloads must be between 1 and 100");
        }
    }

    private String generateShareToken() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
