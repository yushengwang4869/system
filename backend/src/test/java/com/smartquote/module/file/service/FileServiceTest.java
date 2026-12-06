package com.smartquote.module.file.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.config.MinioProperties;
import com.smartquote.module.file.vo.FileVO;
import io.minio.MinioClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @Mock
    private MinioClient minioClient;

    private FileService fileService;

    @BeforeEach
    void setUp() {
        MinioProperties properties = new MinioProperties();
        properties.setEndpoint("http://127.0.0.1:9000/");
        properties.setBucket("smartquote");
        fileService = new FileService(minioClient, properties);
    }

    @Test
    void shouldUploadImageAndReturnPublicUrl() throws Exception {
        when(minioClient.bucketExists(any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", new byte[]{1, 2, 3});

        FileVO vo = fileService.upload(file, "PRODUCT_IMAGE");

        assertThat(vo.getFileId()).startsWith("product_image/").endsWith(".png");
        assertThat(vo.getUrl()).isEqualTo("http://127.0.0.1:9000/smartquote/" + vo.getFileId());
        assertThat(vo.getName()).isEqualTo("logo.png");
        assertThat(vo.getSize()).isEqualTo(3);
        assertThat(vo.getContentType()).isEqualTo("image/png");
        verify(minioClient).putObject(any());
        verify(minioClient).setBucketPolicy(any());
    }

    @Test
    void shouldCreateBucketWhenMissing() throws Exception {
        when(minioClient.bucketExists(any())).thenReturn(false);
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.webp", "image/webp", new byte[]{1});

        fileService.upload(file, "attachment");

        verify(minioClient).makeBucket(any());
        verify(minioClient).setBucketPolicy(any());
    }

    @Test
    void shouldRejectUnsupportedExtension() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "anim.gif", "image/gif", new byte[]{1});

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FILE_TYPE_UNSUPPORTED);
                    assertThat(ex.getErrorCode().getCode()).isEqualTo(41501);
                });
        verify(minioClient, never()).bucketExists(any());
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
    void shouldAcceptDocumentBetween5MbAnd20Mb() throws Exception {
        when(minioClient.bucketExists(any())).thenReturn(true);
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
    void shouldWrapMinioFailure() throws Exception {
        when(minioClient.bucketExists(any())).thenReturn(true);
        when(minioClient.putObject(any())).thenThrow(new RuntimeException("minio down"));
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[]{1});

        assertThatThrownBy(() -> fileService.upload(file, "product-image"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR));
    }
}
