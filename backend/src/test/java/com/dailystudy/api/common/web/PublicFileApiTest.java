package com.dailystudy.api.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.dailystudy.api.common.error.GlobalExceptionHandler;
import com.dailystudy.api.common.storage.FileStorage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PublicFileApiTest {
    @TempDir
    Path directory;
    private FileStorage storage;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        storage = new FileStorage(directory.toString(), "/api/public/files");
        // File downloads use only the storage component.
        var controller = new PublicController(null, null, storage);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void returnsStoredPng() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/StsAAAAASUVORK5CYII=");
        var file = storage.store(new ByteArrayInputStream(png), "png");
        mvc.perform(get(file.url()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(png));
    }

    @Test
    void reportsMissingFile() throws Exception {
        mvc.perform(get("/api/public/files/missing.png"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
