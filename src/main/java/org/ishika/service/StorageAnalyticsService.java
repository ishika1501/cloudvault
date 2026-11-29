package org.ishika.service;

import java.util.UUID;
import org.ishika.response.StorageAnalyticsResponse;

public interface StorageAnalyticsService {
  StorageAnalyticsResponse getStorageAnalytics(UUID userId);
}