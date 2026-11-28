package org.ishika.service;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.ishika.model.FileMetaData;
import org.ishika.request.FileRequest;
import org.ishika.request.FileUploadSessionRequest;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {

  FileMetaData createFile(FileRequest request);

  FileMetaData uploadFile(MultipartFile file, String folderId, UUID userId) throws IOException;
  String generateDownloadUrl(String fileId, UUID userId);
  void softDeleteFile(String fileId, UUID userId);
  void hardDeleteFile(String fileId, UUID userId);
  void restoreFile(String fileId, UUID userId);
  void renameFile(String fileId, String newFileName, UUID userId);
  FileMetaData starFile(String fileId, UUID userId);
  FileMetaData unstarFile(String fileId, UUID userId);
  List<FileMetaData> getStarredFiles(UUID userId);
  List<FileMetaData> getTrash(UUID userId);
  FileMetaData getFileByIdAndOwner(String fileId, UUID userId);
  void markUploadCompleted(String fileId, UUID userId);
}