package com.sathwik.vaultdrop.repository;

import com.sathwik.vaultdrop.entity.UserEntity;
import com.sathwik.vaultdrop.entity.VaultItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface VaultItemRepository extends JpaRepository<VaultItemEntity, Long> {

    Optional<VaultItemEntity> findByShareToken(String shareToken);

    List<VaultItemEntity> findByOwnerOrderByCreatedAtDesc(UserEntity owner);

    List<VaultItemEntity> findByExpiresAtBefore(Instant now);

    /**
     * Atomically increments downloadCount only if the item has not expired and has remaining downloads.
     * Prevents race conditions when concurrent requests hit a one-time link simultaneously.
     */
    @Modifying
    @Query("UPDATE VaultItemEntity v SET v.downloadCount = v.downloadCount + 1 " +
           "WHERE v.shareToken = :token AND v.downloadCount < v.maxDownloads AND v.expiresAt > :now")
    int incrementDownloadCountIfAllowed(@Param("token") String token, @Param("now") Instant now);
}
