package org.ishika.repository;

import java.util.List;
import java.util.UUID;
import java.sql.Timestamp;
import org.ishika.enums.FileStatus;
import org.ishika.model.FileMetaData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FileRepository extends JpaRepository<FileMetaData, String> {

  List<FileMetaData> findByFolderId(String folderId);

  List<FileMetaData> findByFolderIdAndOwnerIdAndStatusNot(String folderId, UUID ownerId, FileStatus status);

  List<FileMetaData> findByOwnerIdAndIsStarredTrueAndStatusNotOrderByUpdatedAtDesc(UUID ownerId, FileStatus status);

  @Query("SELECT f FROM FileMetaData f WHERE f.ownerId = :userId AND f.status = 'DELETED' ORDER BY f.deletedAt DESC")
  List<FileMetaData> findAllDeletedFiles(@Param("userId") UUID userId);

  List<FileMetaData> findByFolderIdInAndOwnerIdAndStatusNot(List<String> folderIds, UUID ownerId, FileStatus status);

  List<FileMetaData> findByFolderIdInAndOwnerIdAndStatusAndDeletedAt(
      List<String> folderIds,
      UUID ownerId,
      FileStatus status,
      Timestamp deletedAt
  );
}