package org.ishika.service;

import java.util.List;
import java.util.UUID;

import org.ishika.enums.FileStatus;
import org.ishika.repository.FileRepository;
import org.ishika.response.StorageAnalyticsResponse;
import org.ishika.response.StorageCategoryResponse;
import org.ishika.service.StorageAnalyticsService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StorageAnalyticsServiceImpl implements StorageAnalyticsService {
  private final FileRepository fileRepository;

  @Override
  public StorageAnalyticsResponse getStorageAnalytics(UUID userId) {
    Long totalUsed = fileRepository.calculateStorageUsed(userId, FileStatus.COMPLETED);
    List<Object[]> results = fileRepository.getStorageBreakdown(userId, FileStatus.COMPLETED);
    List<StorageCategoryResponse> breakdown = results.stream().map(
        row -> new StorageCategoryResponse((String) row[0], ((Number) row[1]).longValue(),
            ((Number) row[2]).longValue())).toList();
    long totalFiles = breakdown.stream().mapToLong(StorageCategoryResponse::getFileCount).sum();
    return new StorageAnalyticsResponse(totalUsed == null ? 0L : totalUsed, totalFiles, breakdown);
  }
}