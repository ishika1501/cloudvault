
package org.ishika.service;

import java.util.List;
import java.util.UUID;

import org.ishika.model.Folder;
import org.ishika.request.FolderRequest;
import org.ishika.response.FolderContentsResponse;

public interface FolderService {
  Folder createFolder(FolderRequest folderRequest);
  Folder updateFolder(FolderRequest folderRequest, String folderId);
  FolderContentsResponse getFolderContents(String folderId, UUID userId);
  Folder getFolderOrThrow(String folderId);
  Folder getFolderForUserOrThrow(String folderId, UUID userId);
  void deleteFolder(String folderId, UUID userId);
  Folder getRootFolder(UUID userId);
  List<Folder> getDeletedFolders(UUID userId);
  void restoreFolder(String folderId, UUID userId);
  void permanentlyDeleteFolder(String folderId, UUID userId);
}
