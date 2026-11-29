package org.ishika.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.ishika.enums.FileStatus;
import org.ishika.repository.FileRepository;
import org.ishika.repository.FolderRepository;
import org.ishika.response.SearchResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SearchServiceImpl implements SearchService {

  private final FileRepository fileRepository;
  private final FolderRepository folderRepository;

  @Override
  public SearchResponse search(String query, UUID userId) {
    if (query == null || query.trim().isEmpty()) {
      return new SearchResponse(java.util.Collections.emptyList(), java.util.Collections.emptyList());
    }
    String searchText = query.trim();
    var files = fileRepository.findByOwnerIdAndFileNameContainingIgnoreCaseAndStatusNotOrderByUpdatedAtDesc(userId,
        searchText, FileStatus.DELETED);
    var folders = folderRepository.findByUserIdAndFolderNameContainingIgnoreCaseAndDeletedAtIsNull(userId, searchText);
    return new SearchResponse(files, folders);
  }
}
