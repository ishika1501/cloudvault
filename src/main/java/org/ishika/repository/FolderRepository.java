package org.ishika.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.ishika.model.Folder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FolderRepository extends JpaRepository<Folder, String> {

  // Active folders inside a parent folder
  List<Folder> findByParentIdAndUserIdAndDeletedAtIsNull(
      String parentId, UUID userId);

  // Active root folder
  Optional<Folder> findByUserIdAndFolderNameAndParentIdIsNullAndDeletedAtIsNull(
      UUID userId, String folderName);

  // Find deleted folders belonging to a user
  List<Folder> findByUserIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(
      UUID userId);
}