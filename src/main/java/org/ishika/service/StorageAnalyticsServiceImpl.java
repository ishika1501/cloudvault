package org.ishika.service;

import java.util.List;
import java.util.UUID;

import org.ishika.enums.FileStatus;
import org.ishika.repository.FileRepository;
import org.ishika.repository.FolderRepository;
import org.ishika.response.StorageAnalyticsResponse;
import org.ishika.response.StorageCategoryResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StorageAnalyticsServiceImpl implements StorageAnalyticsService {

  private final FileRepository fileRepository;
  private final FolderRepository folderRepository;

  @Override
  public StorageAnalyticsResponse getStorageAnalytics(UUID userId) {
    Long totalUsed = fileRepository.calculateTotalStorageUsed(userId, FileStatus.DELETED);
    long totalFiles = fileRepository.countAllNonDeletedFiles(userId, FileStatus.DELETED);
    long totalFolders = folderRepository.countByUserIdAndDeletedAtIsNull(userId);
    List<Object[]> results = fileRepository.getStorageBreakdown(
        userId, FileStatus.DELETED);
    List<StorageCategoryResponse> breakdown = results.stream().map(
        row -> new StorageCategoryResponse((String) row[0], ((Number) row[1]).longValue(),
            ((Number) row[2]).longValue())).toList();
    return new StorageAnalyticsResponse(totalUsed == null ? 0L : totalUsed, totalFiles, totalFolders, breakdown);
  }
}
