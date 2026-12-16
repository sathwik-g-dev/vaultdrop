package com.sathwik.vaultdrop.dto;

import com.sathwik.vaultdrop.entity.VaultItemEntity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.core.io.Resource;

import java.time.Instant;

public final class VaultDtos {

    public record CreateSnippetRequest(
            @NotBlank String title,
            @NotBlank String content,
            @Min(1) @Max(10080) int expiryMinutes,
            @Min(1) @Max(100) int maxDownloads,
            String accessPassword
    ) {}

    public record DownloadRequest(String accessPassword) {}

    public record VaultItemResponse(
            String shareToken,
            String itemType,
            String originalName,
            String contentType,
            long fileSize,
            Instant expiresAt,
            int maxDownloads,
            int downloadCount,
            boolean passwordProtected,
            boolean expired,
            Instant createdAt
    ) {
        public static VaultItemResponse from(VaultItemEntity item, Instant now) {
            return new VaultItemResponse(
                    item.getShareToken(),
                    item.getItemType().name(),
                    item.getOriginalName(),
                    item.getContentType(),
                    item.getFileSize(),
                    item.getExpiresAt(),
                    item.getMaxDownloads(),
                    item.getDownloadCount(),
                    item.isPasswordProtected(),
                    item.isExpired(now),
                    item.getCreatedAt()
            );
        }
    }

    public record DownloadedPayload(
            String originalName,
            String contentType,
            String itemType,
            long fileSize,
            Resource fileResource,
            String snippetText
    ) {}
}
