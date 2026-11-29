package org.ishika.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.ishika.model.Folder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FolderRepository extends JpaRepository<Folder, String> {
  List<Folder> findByParentIdAndUserIdAndDeletedAtIsNull(String parentId, UUID userId);
  Optional<Folder> findByUserIdAndFolderNameAndParentIdIsNullAndDeletedAtIsNull(UUID userId, String folderName);
  List<Folder> findByUserIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID userId);
  List<Folder> findByUserIdAndFolderNameContainingIgnoreCaseAndDeletedAtIsNull(UUID userId, String folderName);
  long countByUserIdAndDeletedAtIsNull(UUID userId);
}