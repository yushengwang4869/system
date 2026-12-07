package com.smartquote.module.file.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalFileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldWriteFileAndReturnPublicUrl() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(tempDir.toString(), "/files/");
        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", new byte[]{1, 2, 3});

        String url = storage.store("product_image/202612/logo.png", file, "image/png");

        assertThat(url).isEqualTo("/files/product_image/202612/logo.png");
        assertThat(Files.readAllBytes(tempDir.resolve("product_image/202612/logo.png")))
                .containsExactly(1, 2, 3);
    }
}
