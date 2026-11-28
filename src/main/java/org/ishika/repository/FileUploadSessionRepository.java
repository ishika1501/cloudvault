package org.ishika.repository;

import java.util.Optional;
import java.util.UUID;
import org.ishika.model.FileUploadSession;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FileUploadSessionRepository
    extends JpaRepository<FileUploadSession, String> {

  Optional<FileUploadSession> findByIdAndOwnerId(
      String id, UUID ownerId
  );
}