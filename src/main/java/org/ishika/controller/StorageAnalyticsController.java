
package org.ishika.controller;

import org.ishika.response.StorageAnalyticsResponse;
import org.ishika.security.CurrentUserService;
import org.ishika.service.StorageAnalyticsService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
@RestController
@RequestMapping("/api/v1/storage")
@RequiredArgsConstructor
public class StorageAnalyticsController {

  private final StorageAnalyticsService storageAnalyticsService;
  private final CurrentUserService currentUserService;

  @GetMapping("/analytics")
  public ResponseEntity<StorageAnalyticsResponse> getStorageAnalytics() {

    UUID userId = currentUserService.getCurrentUserId();

    return ResponseEntity.ok(
        storageAnalyticsService.getStorageAnalytics(userId)
    );
  }
}
