package org.ishika.response;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class StorageAnalyticsResponse {
  private long totalUsedBytes;
  private long totalFiles;
  private long totalFolders;
  private List<StorageCategoryResponse> breakdown;
}
