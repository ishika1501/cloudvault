package org.ishika.response;

public record UploadedPartResponse(
    Integer partNumber,
    Long size,
    String eTag
) {}