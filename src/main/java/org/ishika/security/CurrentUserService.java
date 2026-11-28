package org.ishika.security;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

  public UUID getCurrentUserId() {
    Authentication authentication =
        SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null
        || !authentication.isAuthenticated()
        || "anonymousUser".equals(authentication.getPrincipal())) {
      throw new AccessDeniedException("User is not authenticated");
    }

    try {
      return UUID.fromString(authentication.getPrincipal().toString());
    } catch (IllegalArgumentException e) {
      throw new AccessDeniedException("Invalid authenticated user");
    }
  }
}
