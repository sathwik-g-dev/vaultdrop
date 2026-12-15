package com.sathwik.vaultdrop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VaultControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullFlow_registerUploadOneTimeFileAndEnforceLimit() throws Exception {
        String regJson = """
                {
                  "username": "alice",
                  "email": "alice@example.com",
                  "password": "password123"
                }
                """;

        String authBody = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String jwt = objectMapper.readTree(authBody).get("token").asText();

        MockMultipartFile file = new MockMultipartFile(
                "file", "hello.txt", "text/plain", "VaultDrop secret".getBytes()
        );

        String uploadBody = mockMvc.perform(multipart("/api/vault/upload")
                        .file(file)
                        .param("expiryMinutes", "30")
                        .param("maxDownloads", "1")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shareToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        JsonNode uploaded = objectMapper.readTree(uploadBody);
        String shareToken = uploaded.get("shareToken").asText();

        // First download succeeds
        mockMvc.perform(post("/api/vault/download/" + shareToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("VaultDrop secret"));

        // Second download is rejected with 410 Gone
        mockMvc.perform(post("/api/vault/download/" + shareToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isGone());

        // Network info endpoint is publicly accessible
        mockMvc.perform(get("/api/vault/network-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lanBaseUrl").exists());
    }
}
