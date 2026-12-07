package com.smartquote.module.file.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.file.storage.FileStorage;
import com.smartquote.module.file.vo.FileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @Mock
    private FileStorage fileStorage;

    private FileService fileService;

    @BeforeEach
    void setUp() {
        fileService = new FileService(fileStorage);
    }

    @Test
    void shouldUploadImageAndReturnPublicUrl() {
        when(fileStorage.store(anyString(), any(), anyString())).thenReturn("/files/product_image/a.png");
        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", new byte[]{1, 2, 3});

        FileVO vo = fileService.upload(file, "PRODUCT_IMAGE");

        assertThat(vo.getFileId()).startsWith("product_image/").endsWith(".png");
        assertThat(vo.getUrl()).isEqualTo("/files/product_image/a.png");
        assertThat(vo.getName()).isEqualTo("logo.png");
        assertThat(vo.getSize()).isEqualTo(3);
        assertThat(vo.getContentType()).isEqualTo("image/png");
        verify(fileStorage).store(anyString(), any(), anyString());
    }

    @Test
    void shouldRejectUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "anim.gif", "image/gif", new byte[]{1});

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FILE_TYPE_UNSUPPORTED);
                    assertThat(ex.getErrorCode().getCode()).isEqualTo(41501);
                });
        verify(fileStorage, never()).store(anyString(), any(), anyString());
    }

    @Test
    void shouldRejectImageLargerThan5Mb() {
        byte[] content = new byte[(int) (5 * 1024 * 1024) + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.jpg", "image/jpeg", content);

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode().getCode()).isEqualTo(41301));
    }

    @Test
    void shouldAcceptDocumentBetween5MbAnd20Mb() {
        when(fileStorage.store(anyString(), any(), anyString())).thenReturn("/files/document/a.pdf");
        byte[] content = new byte[6 * 1024 * 1024];
        MockMultipartFile file = new MockMultipartFile("file", "manual.pdf", "application/pdf", content);

        FileVO vo = fileService.upload(file, "document");

        assertThat(vo.getUrl()).endsWith(".pdf");
    }

    @Test
    void shouldRejectDocumentLargerThan20Mb() {
        byte[] content = new byte[20 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "huge.pdf", "application/pdf", content);

        assertThatThrownBy(() -> fileService.upload(file, "document"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode().getCode()).isEqualTo(41301));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "", "application/octet-stream", new byte[0]);

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldWrapStorageFailure() {
        when(fileStorage.store(anyString(), any(), anyString())).thenThrow(new RuntimeException("disk down"));
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[]{1});

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR));
    }
}
