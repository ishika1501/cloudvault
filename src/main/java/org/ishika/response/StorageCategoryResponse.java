package org.ishika.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class StorageCategoryResponse {
  private String contentType;
  private long usedBytes;
  private long fileCount;
}

