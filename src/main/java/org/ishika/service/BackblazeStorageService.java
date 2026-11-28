package org.ishika.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.ListPartsRequest;
import software.amazon.awssdk.services.s3.model.ListPartsResponse;
import software.amazon.awssdk.services.s3.model.Part;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import java.util.List;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;
import software.amazon.awssdk.services.s3.model.UploadPartResponse;

@Service
@RequiredArgsConstructor
public class BackblazeStorageService implements StorageService {

  private final S3Client s3Client;

  @Value("${backblaze.b2.bucket}")
  private String bucketName;

  @Override
  public String initiateMultipartUpload(String objectKey, String contentType) {
    CreateMultipartUploadRequest request = CreateMultipartUploadRequest.builder().bucket(bucketName).key(objectKey)
        .contentType(contentType).build();
    CreateMultipartUploadResponse response = s3Client.createMultipartUpload(request);
    return response.uploadId();
  }

  @Override
  public List<Part> listParts(String objectKey, String uploadId) {
    List<Part> allParts = new ArrayList<>();
    Integer partNumberMarker = null;
    while (true) {
      ListPartsRequest.Builder requestBuilder = ListPartsRequest.builder().bucket(bucketName).key(objectKey)
          .uploadId(uploadId);

      if (partNumberMarker != null) {
        requestBuilder.partNumberMarker(partNumberMarker);
      }
      ListPartsResponse response = s3Client.listParts(requestBuilder.build());
      allParts.addAll(response.parts());
      if (!response.isTruncated()) {
        break;
      }
      partNumberMarker = response.nextPartNumberMarker();
    }
    return allParts;
  }

  @Override
  public String uploadPart(String objectKey, String uploadId, int partNumber, byte[] chunk) {

    if (chunk == null || chunk.length == 0) {
      throw new IllegalArgumentException("Chunk cannot be empty");
    }

    if (partNumber < 1 || partNumber > 10000) {
      throw new IllegalArgumentException("Invalid part number");
    }

    UploadPartRequest request = UploadPartRequest.builder().bucket(bucketName).key(objectKey).uploadId(uploadId)
        .partNumber(partNumber).contentLength((long) chunk.length).build();

    UploadPartResponse response = s3Client.uploadPart(request, RequestBody.fromBytes(chunk));

    return response.eTag();
  }

  @Override
  public void completeMultipartUpload(String objectKey, String uploadId, List<CompletedPart> completedParts) {
    if (completedParts == null || completedParts.isEmpty()) {
      throw new IllegalArgumentException("No uploaded parts to complete");
    }
    CompletedMultipartUpload multipartUpload = CompletedMultipartUpload.builder().parts(completedParts).build();
    CompleteMultipartUploadRequest request = CompleteMultipartUploadRequest.builder().bucket(bucketName).key(objectKey)
        .uploadId(uploadId).multipartUpload(multipartUpload).build();
    s3Client.completeMultipartUpload(request);
  }

  @Override
  public void abortMultipartUpload(String objectKey, String uploadId) {
    AbortMultipartUploadRequest request = AbortMultipartUploadRequest.builder()
        .bucket(bucketName)
        .key(objectKey)
        .uploadId(uploadId)
        .build();

    s3Client.abortMultipartUpload(request);
  }

  @Override
  public String uploadFile(MultipartFile file) throws IOException {
    String storageKey = "cloudvault/" + UUID.randomUUID();
    String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
    PutObjectRequest request = PutObjectRequest.builder().bucket(bucketName).key(storageKey).contentType(contentType)
        .build();
    try (InputStream inputStream = file.getInputStream()) {
      s3Client.putObject(request, RequestBody.fromInputStream(inputStream, file.getSize()));
    }
    return storageKey;
  }

  @Override
  public void deleteFile(String storageKey) {
    DeleteObjectRequest request = DeleteObjectRequest.builder().bucket(bucketName).key(storageKey).build();
    s3Client.deleteObject(request);
  }
}