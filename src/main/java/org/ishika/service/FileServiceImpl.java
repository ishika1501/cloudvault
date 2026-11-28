package org.ishika.service;

import java.io.IOException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ishika.enums.FileStatus;
import org.ishika.model.FileMetaData;
import org.ishika.repository.FileRepository;
import org.ishika.request.FileRequest;
import org.ishika.utils.CloudVaultUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileServiceImpl implements FileService {

  private final FolderService folderService;
  private final FileRepository fileRepository;
  private final StorageService storageService;

  private final S3Presigner s3Presigner;

  @Value("${backblaze.b2.bucket}")
  private String bucketName;

  @Override
  public FileMetaData createFile(final FileRequest request) {
    validateRequest(request);
    FileMetaData fileMetaData = prepareFileMetaData(request);
    return fileRepository.save(fileMetaData);
  }

  @Override
  @Transactional(readOnly = true)
  public FileMetaData getFileByIdAndOwner(String fileId, UUID userId) {

    return fileRepository.findById(fileId).filter(file -> file.getOwnerId().equals(userId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
  }

  @Override
  public FileMetaData uploadFile(MultipartFile file, String folderId, UUID userId) throws IOException {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File cannot be empty");
    }
    if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File name is required");
    }
    // 2. Check that the folder belongs to the user.
    folderService.getFolderForUserOrThrow(folderId, userId);
    // 3. Upload the actual file to Backblaze.
    String storageKey = storageService.uploadFile(file);
    try {
      // 4. Prepare metadata.
      FileMetaData metadata = new FileMetaData();

      metadata.setFileId(UUID.randomUUID().toString());
      metadata.setFileName(file.getOriginalFilename());
      metadata.setStorageKey(storageKey);
      metadata.setOwnerId(userId);
      metadata.setFolderId(folderId);
      metadata.setSize(file.getSize());
      metadata.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
      metadata.setStatus(FileStatus.PENDING);

      Timestamp now = Timestamp.from(Instant.now());

      metadata.setCreatedAt(now);
      metadata.setUpdatedAt(now);
      // 5. Save metadata in PostgreSQL.
      return fileRepository.save(metadata);

    } catch (RuntimeException exception) {

      // If database saving fails, clean up the uploaded object.
      try {
        storageService.deleteFile(storageKey);
      } catch (RuntimeException cleanupException) {
        log.error("Failed to clean up uploaded object: {}", storageKey, cleanupException);
      }

      throw exception;
    }
  }


  @Override
  public String generateDownloadUrl(String fileId, UUID userId) {

    FileMetaData metadata = fileRepository.findById(fileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
    if (!metadata.getOwnerId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(bucketName).key(metadata.getStorageKey())
        .build();
    GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder().signatureDuration(Duration.ofMinutes(10))
        .getObjectRequest(getObjectRequest).build();

    return s3Presigner.presignGetObject(presignRequest).url().toString();
  }

  @Override
  public void softDeleteFile(String fileId, UUID userId) {
    FileMetaData metadata = fileRepository.findById(fileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));

    if (!metadata.getOwnerId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    if (metadata.getStatus() == FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File already deleted");
    }
    metadata.setPreviousStatus(metadata.getStatus());
    metadata.setStatus(FileStatus.DELETED);
    Timestamp now = Timestamp.from(Instant.now());
    metadata.setDeletedAt(now);
    metadata.setUpdatedAt(now);
    fileRepository.save(metadata);
  }

  @Override
  public void hardDeleteFile(String fileId, UUID userId) {
    FileMetaData metadata = fileRepository.findById(fileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
    if (!metadata.getOwnerId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    if (metadata.getStatus() != FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File must be soft deleted before permanent deletion");
    }
    storageService.deleteFile(metadata.getStorageKey());
    fileRepository.delete(metadata);
  }


  @Override
  public void restoreFile(String fileId, UUID userId) {
    FileMetaData metadata = fileRepository.findById(fileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
    if (!metadata.getOwnerId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    if (metadata.getStatus() != FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is not deleted");
    }
    if (metadata.getPreviousStatus() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Previous file status is missing");
    }
    metadata.setStatus(metadata.getPreviousStatus());
    metadata.setPreviousStatus(null);
    metadata.setDeletedAt(null);
    metadata.setUpdatedAt(Timestamp.from(Instant.now()));
    fileRepository.save(metadata);
  }

  @Override
  public void renameFile(String fileId, String newFileName, UUID userId) {
    FileMetaData metadata = fileRepository.findById(fileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));

    if (!metadata.getOwnerId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    if (metadata.getStatus() == FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot rename a deleted file");
    }
    if (newFileName == null || newFileName.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File name cannot be empty");
    }
    metadata.setFileName(newFileName.trim());
    metadata.setUpdatedAt(Timestamp.from(Instant.now()));
    fileRepository.save(metadata);
  }

  @Override
  @Transactional
  public FileMetaData starFile(String fileId, UUID userId) {
    FileMetaData file = fileRepository.findById(fileId).filter(f -> f.getOwnerId().equals(userId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
    if (file.getStatus() == FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    file.setStarred(true);
    return fileRepository.save(file);
  }

  @Override
  @Transactional
  public FileMetaData unstarFile(String fileId, UUID userId) {
    FileMetaData file = fileRepository.findById(fileId).filter(f -> f.getOwnerId().equals(userId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
    if (file.getStatus() == FileStatus.DELETED) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }
    file.setStarred(false);
    return fileRepository.save(file);
  }

  @Override
  @Transactional(readOnly = true)
  public List<FileMetaData> getStarredFiles(UUID userId) {

    return fileRepository.findByOwnerIdAndIsStarredTrueAndStatusNotOrderByUpdatedAtDesc(userId, FileStatus.DELETED);
  }

  @Override
  @Transactional
  public void markUploadCompleted(String fileId, UUID userId) {

    FileMetaData file = getFileByIdAndOwner(fileId, userId);

    file.setStatus(FileStatus.COMPLETED);
    file.setUpdatedAt(Timestamp.from(Instant.now()));

    fileRepository.save(file);
  }

  @Override
  public List<FileMetaData> getTrash(final UUID userId) {
    return fileRepository.findAllDeletedFiles(userId);
  }

  private FileMetaData prepareFileMetaData(FileRequest request) {
    FileMetaData metadata = new FileMetaData();
    String fileId = UUID.randomUUID().toString();
    metadata.setFileId(fileId);
    metadata.setStorageKey(CloudVaultUtils.generateObjectKey(request.getUserId(), fileId));
    metadata.setOwnerId(request.getUserId());
    metadata.setFolderId(request.getFolderId());
    metadata.setFileName(request.getName());
    metadata.setSize(request.getSizeBytes());
    metadata.setContentType(request.getContentType() != null ? request.getContentType() : "application/octet-stream");
    metadata.setStatus(FileStatus.PENDING);
    Timestamp now = Timestamp.from(Instant.now());
    metadata.setCreatedAt(now);
    metadata.setUpdatedAt(now);
    return metadata;
  }

  private void validateRequest(FileRequest request) {
    folderService.getFolderForUserOrThrow(request.getFolderId(), request.getUserId());
  }
}