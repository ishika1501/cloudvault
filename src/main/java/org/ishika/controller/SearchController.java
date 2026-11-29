package org.ishika.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.ishika.response.SearchResponse;
import org.ishika.security.CurrentUserService;
import org.ishika.service.SearchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

  private final SearchService searchService;
  private final CurrentUserService currentUserService;

  @GetMapping
  public ResponseEntity<SearchResponse> search(@RequestParam("q") String query) {
    UUID userId = currentUserService.getCurrentUserId();

    return ResponseEntity.ok(searchService.search(query, userId));
  }
}
