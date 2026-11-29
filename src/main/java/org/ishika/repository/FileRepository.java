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

  List<FileMetaData> findByFolderIdInAndOwnerIdAndStatusAndDeletedAt(List<String> folderIds, UUID ownerId,
      FileStatus status, Timestamp deletedAt);

  List<FileMetaData> findByOwnerIdAndFileNameContainingIgnoreCaseAndStatusNotOrderByUpdatedAtDesc(UUID ownerId,
      String fileName, FileStatus status);


  @Query("""
          SELECT COALESCE(SUM(f.size), 0)
          FROM FileMetaData f
          WHERE f.ownerId = :userId
            AND f.status = :status
      """)
  Long calculateStorageUsed(@Param("userId") UUID userId, @Param("status") FileStatus status);

  @Query("""
          SELECT f.contentType, SUM(f.size), COUNT(f)
          FROM FileMetaData f
          WHERE f.ownerId = :userId
            AND f.status <> :status
          GROUP BY f.contentType
          ORDER BY SUM(f.size) DESC
      """)
  List<Object[]> getStorageBreakdown(@Param("userId") UUID userId, @Param("status") FileStatus status);

  @Query("""
          SELECT COALESCE(SUM(f.size), 0)
          FROM FileMetaData f
          WHERE f.ownerId = :userId
            AND f.status <> :deletedStatus
      """)
  Long calculateTotalStorageUsed(@Param("userId") UUID userId, @Param("deletedStatus") FileStatus deletedStatus);

  @Query("""
          SELECT COUNT(f)
          FROM FileMetaData f
          WHERE f.ownerId = :userId
            AND f.status <> :deletedStatus
      """)
  long countAllNonDeletedFiles(@Param("userId") UUID userId, @Param("deletedStatus") FileStatus deletedStatus);
}