package com.sathwik.vaultdrop.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Metadata for an expiring file or text snippet shared via VaultDrop.
 */
@Entity
@Table(name = "vault_items", indexes = {
        @Index(name = "idx_vault_share_token", columnList = "shareToken", unique = true),
        @Index(name = "idx_vault_expires_at", columnList = "expiresAt")
})
public class VaultItemEntity {

    public enum ItemType {
        FILE,
        SNIPPET
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String shareToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ItemType itemType;

    @Column(nullable = false, length = 255)
    private String originalName;

    @Column(nullable = false, length = 120)
    private String contentType;

    @Column(nullable = false)
    private long fileSize;

    @Column(length = 120)
    private String storageKey;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String snippetText;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int maxDownloads;

    @Column(nullable = false)
    private int downloadCount = 0;

    @Column(length = 120)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private UserEntity owner;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public VaultItemEntity() {
    }

    public Long getId() {
        return id;
    }

    public String getShareToken() {
        return shareToken;
    }

    public void setShareToken(String shareToken) {
        this.shareToken = shareToken;
    }

    public ItemType getItemType() {
        return itemType;
    }

    public void setItemType(ItemType itemType) {
        this.itemType = itemType;
    }

    public String getOriginalName() {
        return originalName;
    }

    public void setOriginalName(String originalName) {
        this.originalName = originalName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    public String getSnippetText() {
        return snippetText;
    }

    public void setSnippetText(String snippetText) {
        this.snippetText = snippetText;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public int getMaxDownloads() {
        return maxDownloads;
    }

    public void setMaxDownloads(int maxDownloads) {
        this.maxDownloads = maxDownloads;
    }

    public int getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(int downloadCount) {
        this.downloadCount = downloadCount;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserEntity getOwner() {
        return owner;
    }

    public void setOwner(UserEntity owner) {
        this.owner = owner;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isPasswordProtected() {
        return passwordHash != null && !passwordHash.isBlank();
    }

    public boolean isExpired(Instant now) {
        return expiresAt.isBefore(now) || downloadCount >= maxDownloads;
    }
}
