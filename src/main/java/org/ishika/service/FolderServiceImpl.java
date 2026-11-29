package org.ishika.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.ishika.service.StorageService;
import org.ishika.enums.FileStatus;
import org.ishika.model.FileMetaData;
import org.ishika.model.Folder;
import org.ishika.repository.FileRepository;
import org.ishika.repository.FolderRepository;
import org.ishika.request.FolderRequest;
import org.ishika.response.FolderContentsResponse;

import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.Objects;

@Service
public class FolderServiceImpl implements FolderService {

  private final UserService userService;
  private final FolderRepository folderRepository;
  private final FileRepository fileRepository;
  private final StorageService storageService;

  public FolderServiceImpl(@Lazy UserService userService, FolderRepository folderRepository,
      FileRepository fileRepository, StorageService storageService) {

    this.userService = userService;
    this.folderRepository = folderRepository;
    this.fileRepository = fileRepository;
    this.storageService = storageService;
  }

  @Override
  public Folder createFolder(FolderRequest request) {
    validateCreateRequest(request);
    Folder folder = new Folder();
    folder.setFolderId(UUID.randomUUID().toString());
    folder.setFolderName(request.getFolderName());
    folder.setParentId(request.getParentId());
    folder.setUserId(request.getUserId());

    Timestamp now = Timestamp.from(Instant.now());

    folder.setCreatedAt(now);
    folder.setModifiedAt(now);
    return folderRepository.save(folder);
  }

  // Update folder
  @Override
  public Folder updateFolder(FolderRequest request, String folderId) {
    Folder folder = getFolderForUserOrThrow(folderId, request.getUserId());
    validateParentFolder(request.getParentId(), request.getUserId());
    if (request.getParentId() != null && isDescendantOrSame(request.getParentId(), folderId, request.getUserId())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "A folder cannot be moved inside itself or its descendants");
    }
    folder.setFolderName(request.getFolderName());
    folder.setParentId(request.getParentId());
    folder.setModifiedAt(Timestamp.from(Instant.now()));
    return folderRepository.save(folder);
  }

  private boolean isDescendantOrSame(String targetId, String folderId, UUID userId) {
    String currentId = targetId;
    while (currentId != null) {
      if (currentId.equals(folderId)) {
        return true;
      }
      Folder current = getFolderForUserOrThrow(currentId, userId);
      currentId = current.getParentId();
    }
    return false;
  }

  // Get folder contents
  @Override
  public FolderContentsResponse getFolderContents(String folderId, UUID userId) {
    getFolderForUserOrThrow(folderId, userId);
    List<Folder> folders = folderRepository.findByParentIdAndUserIdAndDeletedAtIsNull(folderId, userId);
    List<FileMetaData> files = fileRepository.findByFolderIdAndOwnerIdAndStatusNot(folderId, userId,
        FileStatus.DELETED);
    return new FolderContentsResponse(folders, files);
  }

  // Get root folder
  @Override
  public Folder getRootFolder(UUID userId) {
    return folderRepository.findByUserIdAndFolderNameAndParentIdIsNullAndDeletedAtIsNull(userId, "home")
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Root folder not found"));
  }

  // Get folder by ID
  @Override
  public Folder getFolderOrThrow(String folderId) {
    return folderRepository.findById(folderId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
  }

  // Get folder only if it belongs to the current user and is active.
  @Override
  public Folder getFolderForUserOrThrow(String folderId, UUID userId) {
    Folder folder = getFolderOrThrow(folderId);
    if (!folder.getUserId().equals(userId) || folder.getDeletedAt() != null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found");
    }
    return folder;
  }

  // Get deleted folders for Trash.
  @Override
  @Transactional(readOnly = true)
  public List<Folder> getDeletedFolders(UUID userId) {
    return folderRepository.findByUserIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(userId);
  }

  // Soft delete folder and all active descendants and their files.
  @Override
  @Transactional
  public void deleteFolder(String folderId, UUID userId) {
    Folder rootFolder = getFolderForUserOrThrow(folderId, userId);
    if (rootFolder.getParentId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot delete the root folder");
    }
    Timestamp now = Timestamp.from(Instant.now());
    List<Folder> foldersToDelete = new ArrayList<>();
    collectActiveFolders(rootFolder, userId, foldersToDelete);
    List<String> folderIds = new ArrayList<>();
    for (Folder folder : foldersToDelete) {
      folder.setDeletedAt(now);
      folder.setModifiedAt(now);
      folderIds.add(folder.getFolderId());
    }
    folderRepository.saveAll(foldersToDelete);
    List<FileMetaData> files = fileRepository.findByFolderIdInAndOwnerIdAndStatusNot(folderIds, userId,
        FileStatus.DELETED);
    for (FileMetaData file : files) {
      file.setPreviousStatus(file.getStatus());
      file.setStatus(FileStatus.DELETED);
      file.setDeletedAt(now);
      file.setUpdatedAt(now);
    }
    fileRepository.saveAll(files);
  }

  @Override
  @Transactional
  public void permanentlyDeleteFolder(String folderId, UUID userId) {

    Folder rootFolder = folderRepository.findById(folderId).filter(folder -> folder.getUserId().equals(userId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));

    if (rootFolder.getDeletedAt() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Folder is not in Trash");
    }

    if (rootFolder.getParentId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot permanently delete the root folder");
    }

    List<Folder> deletedFolders = folderRepository.findByUserIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(userId);
    List<Folder> foldersToDelete = new ArrayList<>();
    collectAllFolders(rootFolder, userId, deletedFolders, foldersToDelete);
    List<FileMetaData> filesToDelete = new ArrayList<>();
    for (Folder folder : foldersToDelete) {
      List<FileMetaData> folderFiles = fileRepository.findByFolderId(folder.getFolderId());

      for (FileMetaData file : folderFiles) {
        if (userId.equals(file.getOwnerId())) {
          filesToDelete.add(file);
        }
      }
    }
    for (FileMetaData file : filesToDelete) {
      if (file.getStorageKey() != null && !file.getStorageKey().isBlank()) {
        storageService.deleteFile(file.getStorageKey());
      }
    }
    fileRepository.deleteAll(filesToDelete);
    folderRepository.deleteAll(foldersToDelete);
  }

  @Override
  @Transactional
  public void restoreFolder(String folderId, UUID userId) {
    Folder rootFolder = folderRepository.findById(folderId).filter(folder -> folder.getUserId().equals(userId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
    if (rootFolder.getDeletedAt() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Folder is not deleted");
    }

    if (rootFolder.getParentId() != null) {
      Folder parent = folderRepository.findById(rootFolder.getParentId())
          .filter(folder -> folder.getUserId().equals(userId))
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parent folder not found"));
      if (parent.getDeletedAt() != null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Restore the parent folder first");
      }
    }

    Timestamp deletionTime = rootFolder.getDeletedAt();
    Timestamp now = Timestamp.from(Instant.now());
    List<Folder> deletedFolders = folderRepository.findByUserIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(userId);
    Map<String, List<Folder>> childrenMap = new HashMap<>();
    for (Folder folder : deletedFolders) {
      if (deletionTime.equals(folder.getDeletedAt())) {
        childrenMap.computeIfAbsent(folder.getParentId(), key -> new ArrayList<>()).add(folder);
      }
    }

    List<Folder> foldersToRestore = new ArrayList<>();
    collectDeletedFolders(rootFolder, deletionTime, childrenMap, foldersToRestore);
    List<String> folderIds = new ArrayList<>();
    for (Folder folder : foldersToRestore) {
      folder.setDeletedAt(null);
      folder.setModifiedAt(now);
      folderIds.add(folder.getFolderId());
    }
    folderRepository.saveAll(foldersToRestore);
    // Restore only files deleted together with this folder hierarchy.
    List<FileMetaData> files = fileRepository.findByFolderIdInAndOwnerIdAndStatusAndDeletedAt(folderIds, userId,
        FileStatus.DELETED, deletionTime);
    for (FileMetaData file : files) {
      if (file.getPreviousStatus() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "Previous file status is missing for " + file.getFileName());
      }
      file.setStatus(file.getPreviousStatus());
      file.setPreviousStatus(null);
      file.setDeletedAt(null);
      file.setUpdatedAt(now);
    }
    fileRepository.saveAll(files);
  }

  // Recursively collect active folders before deletion.
  private void collectActiveFolders(Folder folder, UUID userId, List<Folder> result) {
    result.add(folder);
    List<Folder> children = folderRepository.findByParentIdAndUserIdAndDeletedAtIsNull(folder.getFolderId(), userId);
    for (Folder child : children) {
      collectActiveFolders(child, userId, result);
    }
  }

  // Recursively collect deleted folders from the same deletion operation.
  private void collectDeletedFolders(Folder folder, Timestamp deletionTime, Map<String, List<Folder>> childrenMap,
      List<Folder> result) {
    if (folder.getDeletedAt() == null || !deletionTime.equals(folder.getDeletedAt())) {
      return;
    }
    result.add(folder);
    List<Folder> children = childrenMap.getOrDefault(folder.getFolderId(), new ArrayList<>());
    for (Folder child : children) {
      collectDeletedFolders(child, deletionTime, childrenMap, result);
    }
  }

  // Validate create request.
  private void validateCreateRequest(FolderRequest request) {
    userService.getUserByIdOrThrow(request.getUserId());
    validateParentFolder(request.getParentId(), request.getUserId());
  }

  // Validate parent folder.
  private void validateParentFolder(String parentId, UUID userId) {
    if (parentId == null) {
      return;
    }
    getFolderForUserOrThrow(parentId, userId);
  }

  private void collectAllFolders(Folder folder, UUID userId, List<Folder> deletedFolders, List<Folder> result) {
    result.add(folder);
    List<Folder> children = new ArrayList<>();
    children.addAll(folderRepository.findByParentIdAndUserIdAndDeletedAtIsNull(folder.getFolderId(), userId));

    for (Folder deletedFolder : deletedFolders) {
      if (Objects.equals(deletedFolder.getParentId(), folder.getFolderId())) {
        children.add(deletedFolder);
      }
    }

    for (Folder child : children) {
      collectAllFolders(child, userId, deletedFolders, result);
    }
  }
}
