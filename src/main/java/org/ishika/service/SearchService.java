package org.ishika.service;

import java.util.UUID;
import org.ishika.response.SearchResponse;

public interface SearchService {
  SearchResponse search(String query, UUID userId);
}
