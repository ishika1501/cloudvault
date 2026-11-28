package org.ishika.service;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import software.amazon.awssdk.services.s3.model.Part;
import software.amazon.awssdk.services.s3.model.CompletedPart;

public interface StorageService {
  String initiateMultipartUpload(String objectKey, String contentType);
  String uploadPart(String objectKey, String uploadId, int partNumber, byte[] chunk);
  String uploadFile(MultipartFile file) throws IOException;
  List<Part> listParts(String objectKey, String uploadId);
  void deleteFile(String storageKey);
  void completeMultipartUpload(String objectKey, String uploadId, List<CompletedPart> completedParts);
  void abortMultipartUpload(String objectKey, String uploadId);
}