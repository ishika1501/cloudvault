package org.ishika.service;

import static org.ishika.model.FileUploadSessionStatus.INITIATED;
import static org.ishika.model.FileUploadSessionStatus.INITIATING;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.ishika.enums.FileStatus;
import org.ishika.model.FileMetaData;
import org.ishika.model.FileUploadSession;
import org.ishika.model.FileUploadSessionStatus;
import org.ishika.repository.FileUploadSessionRepository;
import org.ishika.request.FileRequest;
import org.ishika.request.FileUploadSessionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.Part;

@Service
@RequiredArgsConstructor
public class FileUploadSessionServiceImpl implements FileUploadSessionService {

  private final FileService fileService;
  private final FolderService folderService;
  private final StorageService storageService;
  private final FileUploadSessionRepository fileUploadSessionRepository;

  @Override
  public FileUploadSession initiateFileUploadSession(final FileUploadSessionRequest request, final UUID ownerId) {
    validateRequest(request, ownerId);
    FileUploadSession fileUploadSession = prepareUploadSession(ownerId);
    fileUploadSessionRepository.save(fileUploadSession);
    final FileMetaData file = fileService.createFile(prepareFileRequest(request, ownerId));
    return postFileCreationTask(fileUploadSession, file);
  }

  @Override
  public void abortUpload(String sessionId, UUID ownerId) {
    FileUploadSession session = fileUploadSessionRepository.findByIdAndOwnerId(sessionId, ownerId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload session not found"));

    if (session.getStatus() != INITIATED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload session cannot be aborted");
    }

    FileMetaData file = fileService.getFileByIdAndOwner(session.getFileId(), ownerId);
    storageService.abortMultipartUpload(file.getStorageKey(), session.getStorageUploadId());
    session.setStatus(FileUploadSessionStatus.ABORTED);
    session.setUpdatedAt(Timestamp.from(Instant.now()));
    fileUploadSessionRepository.save(session);
  }

  @Override
  public String uploadPart(String sessionId, int partNumber, byte[] chunk, UUID ownerId) {
    FileUploadSession session = fileUploadSessionRepository.findByIdAndOwnerId(sessionId, ownerId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload session not found"));

    if (session.getStatus() != INITIATED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload session is not active");
    }
    FileMetaData file = fileService.getFileByIdAndOwner(session.getFileId(), ownerId);
    return storageService.uploadPart(file.getStorageKey(), session.getStorageUploadId(), partNumber, chunk);
  }

  @Override
  public List<Part> getUploadedParts(String sessionId, UUID ownerId) {
    FileUploadSession session = fileUploadSessionRepository.findByIdAndOwnerId(sessionId, ownerId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload session not found"));
    if (session.getStatus() != INITIATED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload session is not active");
    }
    FileMetaData file = fileService.getFileByIdAndOwner(session.getFileId(), ownerId);
    return storageService.listParts(file.getStorageKey(), session.getStorageUploadId());
  }

  @Override
  public FileUploadSession completeUpload(String sessionId, UUID ownerId) {
    FileUploadSession session = fileUploadSessionRepository.findByIdAndOwnerId(sessionId, ownerId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload session not found"));
    if (session.getStatus() != INITIATED) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload session is not active");
    }
    FileMetaData file = fileService.getFileByIdAndOwner(session.getFileId(), ownerId);
    List<Part> uploadedParts = storageService.listParts(file.getStorageKey(), session.getStorageUploadId());
    final long chunkSize = 8L * 1024 * 1024;
    long expectedParts = (file.getSize() + chunkSize - 1) / chunkSize;
    if (uploadedParts.size() != expectedParts) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload is incomplete. Some chunks are missing.");
    }

    List<CompletedPart> completedParts = uploadedParts.stream().sorted(Comparator.comparingInt(Part::partNumber))
        .map(part -> CompletedPart.builder().partNumber(part.partNumber()).eTag(part.eTag()).build()).toList();

    storageService.completeMultipartUpload(file.getStorageKey(), session.getStorageUploadId(), completedParts);
    fileService.markUploadCompleted(session.getFileId(), ownerId);
    session.setStatus(FileUploadSessionStatus.COMPLETED);
    session.setUpdatedAt(Timestamp.from(Instant.now()));
    return fileUploadSessionRepository.save(session);
  }

  private FileUploadSession postFileCreationTask(final FileUploadSession fileUploadSession,
      final FileMetaData fileMetaData) {

    final String uploadId = storageService.initiateMultipartUpload(fileMetaData.getStorageKey(),
        fileMetaData.getContentType());
    fileUploadSession.setFileId(fileMetaData.getFileId());
    fileUploadSession.setStatus(INITIATED);
    fileUploadSession.setStorageUploadId(uploadId);
    fileUploadSession.setUpdatedAt(Timestamp.from(Instant.now()));
    return fileUploadSessionRepository.save(fileUploadSession);
  }

  private FileRequest prepareFileRequest(final FileUploadSessionRequest request, final UUID ownerId) {
    FileRequest fileRequest = new FileRequest();
    fileRequest.setName(request.getFileName());
    fileRequest.setUserId(ownerId);
    fileRequest.setContentType(request.getContentType());
    fileRequest.setSizeBytes(request.getSizeBytes());
    fileRequest.setFolderId(request.getFolderId());
    return fileRequest;
  }

  private FileUploadSession prepareUploadSession(final UUID ownerId) {
    FileUploadSession fileUploadSession = new FileUploadSession();
    fileUploadSession.setId(UUID.randomUUID().toString());
    fileUploadSession.setOwnerId(ownerId);
    fileUploadSession.setStatus(INITIATING);
    Instant now = Instant.now();
    fileUploadSession.setCreatedAt(Timestamp.from(now));
    fileUploadSession.setUpdatedAt(Timestamp.from(now));
    return fileUploadSession;
  }

  private void validateRequest(final FileUploadSessionRequest request, final UUID ownerId) {
    folderService.getFolderForUserOrThrow(request.getFolderId(), ownerId);
  }
}
