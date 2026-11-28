package org.ishika.service;

import java.util.UUID;
import org.ishika.model.FileUploadSession;
import org.ishika.request.FileUploadSessionRequest;
import java.util.List;
import software.amazon.awssdk.services.s3.model.Part;

public interface FileUploadSessionService {
  FileUploadSession initiateFileUploadSession(FileUploadSessionRequest request, UUID ownerId);
  String uploadPart(String sessionId, int partNumber, byte[] chunk, UUID ownerId);
  List<Part> getUploadedParts(String sessionId, UUID ownerId);
  FileUploadSession completeUpload(String sessionId, UUID ownerId);
  void abortUpload(String sessionId, UUID ownerId);
}
