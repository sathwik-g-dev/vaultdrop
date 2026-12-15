package com.sathwik.vaultdrop.service;

import com.sathwik.vaultdrop.dto.VaultDtos.CreateSnippetRequest;
import com.sathwik.vaultdrop.entity.UserEntity;
import com.sathwik.vaultdrop.entity.VaultItemEntity;
import com.sathwik.vaultdrop.entity.VaultItemEntity.ItemType;
import com.sathwik.vaultdrop.exception.ApiException;
import com.sathwik.vaultdrop.repository.UserRepository;
import com.sathwik.vaultdrop.repository.VaultItemRepository;
import com.sathwik.vaultdrop.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VaultServiceTest {

    @Mock
    private VaultItemRepository vaultItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private VaultService vaultService;

    @BeforeEach
    void setUp() {
        vaultService = new VaultService(vaultItemRepository, userRepository, storageService, passwordEncoder);
    }

    @Test
    void createSnippet_savesPasswordHashAndReturnsToken() {
        UserEntity user = new UserEntity("sathwik", "sathwik@example.com", "hash");
        when(userRepository.findByUsername("sathwik")).thenReturn(Optional.of(user));
        when(vaultItemRepository.save(any(VaultItemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = vaultService.createSnippet(
                new CreateSnippetRequest("DB Config", "secret=123", 30, 1, "pass123"),
                "sathwik"
        );

        assertNotNull(response.shareToken());
        assertTrue(response.passwordProtected());
        assertEquals(1, response.maxDownloads());
        verify(vaultItemRepository).save(any(VaultItemEntity.class));
    }

    @Test
    void consumeAndDownload_rejectsWrongPassword() {
        VaultItemEntity item = buildActiveSnippet("tok123", passwordEncoder.encode("secret"));
        when(vaultItemRepository.findByShareToken("tok123")).thenReturn(Optional.of(item));

        ApiException ex = assertThrows(ApiException.class,
                () -> vaultService.consumeAndDownload("tok123", "wrong"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(vaultItemRepository, never()).incrementDownloadCountIfAllowed(any(), any());
    }

    @Test
    void consumeAndDownload_returnsGoneWhenAtomicIncrementFails() {
        VaultItemEntity item = buildActiveSnippet("tok123", null);
        when(vaultItemRepository.findByShareToken("tok123")).thenReturn(Optional.of(item));
        when(vaultItemRepository.incrementDownloadCountIfAllowed(eq("tok123"), any())).thenReturn(0);

        ApiException ex = assertThrows(ApiException.class,
                () -> vaultService.consumeAndDownload("tok123", null));

        assertEquals(HttpStatus.GONE, ex.getStatus());
    }

    @Test
    void cleanupExpiredItems_deletesStoredFilesAndRecords() {
        VaultItemEntity expiredFile = new VaultItemEntity();
        expiredFile.setItemType(ItemType.FILE);
        expiredFile.setStorageKey("key-1");
        expiredFile.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));

        when(vaultItemRepository.findByExpiresAtBefore(any())).thenReturn(List.of(expiredFile));

        int removed = vaultService.cleanupExpiredItems();

        assertEquals(1, removed);
        verify(storageService).delete("key-1");
        verify(vaultItemRepository).delete(expiredFile);
    }

    private VaultItemEntity buildActiveSnippet(String token, String passwordHash) {
        VaultItemEntity item = new VaultItemEntity();
        item.setShareToken(token);
        item.setItemType(ItemType.SNIPPET);
        item.setOriginalName("note.txt");
        item.setContentType("text/plain");
        item.setSnippetText("hello");
        item.setMaxDownloads(1);
        item.setDownloadCount(0);
        item.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        item.setPasswordHash(passwordHash);
        return item;
    }
}
