package com.sathwik.vaultdrop.controller;

import com.sathwik.vaultdrop.dto.VaultDtos.*;
import com.sathwik.vaultdrop.service.VaultService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.List;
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
            @RequestParam(required = false) String accessPassword,
            @RequestHeader(value = "X-Client-Id", required = false) String clientId) {
        return vaultService.uploadFile(file, expiryMinutes, maxDownloads, accessPassword, clientId);
    }

    @PostMapping("/snippet")
    @ResponseStatus(HttpStatus.CREATED)
    public VaultItemResponse createSnippet(
            @Valid @RequestBody CreateSnippetRequest request,
            @RequestHeader(value = "X-Client-Id", required = false) String clientId) {
        return vaultService.createSnippet(request, clientId);
    }

    @GetMapping("/network-info")
    public Map<String, String> networkInfo(HttpServletRequest request) {
        String lanIp = detectLanIpv4();
        int port = request.getServerPort();
        String portSuffix = (port == 80 || port == 443) ? "" : ":" + port;
        String lanBaseUrl = lanIp != null ? "http://" + lanIp + portSuffix : "";
        return Map.of("lanBaseUrl", lanBaseUrl);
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

    @GetMapping("/my-links")
    public List<VaultItemResponse> myLinks(
            @RequestHeader(value = "X-Client-Id", required = false) String clientId) {
        return vaultService.getClientLinks(clientId);
    }

    @DeleteMapping("/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeLink(
            @PathVariable String token,
            @RequestHeader(value = "X-Client-Id", required = false) String clientId) {
        vaultService.revokeLink(token, clientId);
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
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.originalName() + "\"")
                .body(payload.fileBytes());
    }

    private String detectLanIpv4() {
        String fallback = null;
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) {
                    continue;
                }
                String name = iface.getDisplayName() != null ? iface.getDisplayName().toLowerCase() : "";
                if (name.contains("virtual") || name.contains("vmware") || name.contains("vbox") || name.contains("wsl") || name.contains("hyper-v")) {
                    continue;
                }
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()
                            && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        String ip = addr.getHostAddress();
                        if (name.contains("wi-fi") || name.contains("wifi") || name.contains("wireless") || name.contains("ethernet")) {
                            return ip;
                        }
                        if (fallback == null) {
                            fallback = ip;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
