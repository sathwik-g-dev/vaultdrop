package com.sathwik.vaultdrop.controller;

import com.sathwik.vaultdrop.dto.VaultDtos.*;
import com.sathwik.vaultdrop.service.VaultService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/vault")
public class VaultController {

    private final VaultService vaultService;

    public VaultController(VaultService vaultService) {
        this.vaultService = vaultService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public VaultItemResponse uploadFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "60") int expiryMinutes,
            @RequestParam(defaultValue = "1") int maxDownloads,
            @RequestParam(required = false) String accessPassword) {
        return vaultService.uploadFile(file, expiryMinutes, maxDownloads, accessPassword);
    }

    @PostMapping("/snippet")
    @ResponseStatus(HttpStatus.CREATED)
    public VaultItemResponse createSnippet(@Valid @RequestBody CreateSnippetRequest request) {
        return vaultService.createSnippet(request);
    }

    @GetMapping("/info/{token}")
    public VaultItemResponse getInfo(@PathVariable String token) {
        return vaultService.getInfo(token);
    }

    @PostMapping("/download/{token}")
    public ResponseEntity<?> downloadWithPassword(
            @PathVariable String token,
            @RequestBody(required = false) DownloadRequest request) {
        String password = request != null ? request.accessPassword() : null;
        return buildDownloadResponse(vaultService.consumeAndDownload(token, password));
    }

    @GetMapping("/download/{token}")
    public ResponseEntity<?> downloadDirect(
            @PathVariable String token,
            @RequestParam(required = false) String password) {
        return buildDownloadResponse(vaultService.consumeAndDownload(token, password));
    }

    private ResponseEntity<?> buildDownloadResponse(DownloadedPayload payload) {
        if ("SNIPPET".equals(payload.itemType())) {
            return ResponseEntity.ok(Map.of(
                    "title", payload.originalName(),
                    "content", payload.snippetText()
            ));
        }
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(payload.contentType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(payload.fileSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.originalName() + "\"")
                .body(payload.fileResource());
    }
}
