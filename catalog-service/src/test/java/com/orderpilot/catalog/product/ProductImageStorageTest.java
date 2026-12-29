package com.orderpilot.catalog.product;

import com.orderpilot.catalog.config.StorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProductImageStorageTest {

    private S3Client s3Client;
    private S3Presigner s3Presigner;
    private ProductImageStorage storage;

    @BeforeEach
    void setUp() {
        s3Client = mock(S3Client.class);
        s3Presigner = mock(S3Presigner.class);
        StorageProperties properties = new StorageProperties(
                "http://localhost:9000",
                null,
                "orderpilot",
                "orderpilot",
                "us-east-1",
                "orderpilot-products",
                Duration.ofMinutes(10));
        storage = new ProductImageStorage(s3Client, s3Presigner, properties);
    }

    @Test
    void createUploadUrlRejectsUnsupportedContentType() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> storage.createUploadUrl(5L, "image/gif"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Unsupported content type: image/gif", ex.getReason());
        verifyNoInteractions(s3Presigner);
    }

    @Test
    void createUploadUrlPresignsObjectUnderProductPrefix() throws Exception {
        PresignedPutObjectRequest presigned = mock(PresignedPutObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("http://localhost:9000/bucket/upload").toURL());
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presigned);

        ImageUploadUrlResponse response = storage.createUploadUrl(5L, " IMAGE/PNG ");

        assertTrue(response.objectKey().startsWith("products/5/"));
        assertTrue(response.objectKey().endsWith(".png"));
        assertEquals("http://localhost:9000/bucket/upload", response.uploadUrl());
        assertEquals(600, response.expiresInSeconds());

        ArgumentCaptor<PutObjectPresignRequest> captor = ArgumentCaptor.forClass(PutObjectPresignRequest.class);
        verify(s3Presigner).presignPutObject(captor.capture());
        PutObjectRequest putObjectRequest = captor.getValue().putObjectRequest();
        assertEquals("orderpilot-products", putObjectRequest.bucket());
        assertEquals(response.objectKey(), putObjectRequest.key());
        assertEquals("image/png", putObjectRequest.contentType());
    }

    @Test
    void createDownloadUrlPresignsGetRequest() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("http://localhost:9000/bucket/download").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

        ProductImageStorage.DownloadUrl download = storage.createDownloadUrl("products/5/key.png");

        assertEquals("http://localhost:9000/bucket/download", download.url());
        assertEquals(600, download.expiresInSeconds());
        ArgumentCaptor<GetObjectPresignRequest> captor = ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(s3Presigner).presignGetObject(captor.capture());
        assertEquals("orderpilot-products", captor.getValue().getObjectRequest().bucket());
        assertEquals("products/5/key.png", captor.getValue().getObjectRequest().key());
    }

    @Test
    void headObjectReturnsSizeAndContentTypeWhenHeadSucceeds() {
        when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
                .contentLength(2048L)
                .contentType("image/png")
                .build());

        ProductImageStorage.ObjectMetadata metadata = storage.headObject("products/5/key.png");

        assertEquals(2048L, metadata.sizeBytes());
        assertEquals("image/png", metadata.contentType());
    }

    @Test
    void headObjectDefaultsMissingContentLengthToZero() {
        when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().build());

        ProductImageStorage.ObjectMetadata metadata = storage.headObject("products/5/key.png");

        assertEquals(0L, metadata.sizeBytes());
    }

    @Test
    void headObjectReturnsNullForMissingKeyOr404() {
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build())
                .thenThrow(S3Exception.builder().statusCode(404).message("not found").build());

        assertNull(storage.headObject("products/5/missing.png"));
        assertNull(storage.headObject("products/5/missing.png"));
    }

    @Test
    void headObjectRethrowsUnexpectedStorageErrors() {
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(500).message("boom").build());

        S3Exception ex = assertThrows(S3Exception.class, () -> storage.headObject("products/5/key.png"));
        assertEquals(500, ex.statusCode());
    }
}
