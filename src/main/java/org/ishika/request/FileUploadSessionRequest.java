
package org.ishika.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FileUploadSessionRequest {

  @NotBlank(message = "Folder ID is required")
  private String folderId;

  @NotBlank(message = "File name is required")
  @Size(max = 255, message = "File name must not exceed 255 characters")
  private String fileName;

  @NotBlank(message = "Content type is required")
  @Size(max = 255, message = "Content type must not exceed 255 characters")
  private String contentType;

  @Positive(message = "File size must be greater than zero")
  private long sizeBytes;
}
