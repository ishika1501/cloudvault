package org.ishika.response;

import java.util.List;
import org.ishika.model.FileMetaData;
import org.ishika.model.Folder;

public class SearchResponse {

  private List<FileMetaData> files;
  private List<Folder> folders;

  public SearchResponse(List<FileMetaData> files, List<Folder> folders) {
    this.files = files;
    this.folders = folders;
  }

  public List<FileMetaData> getFiles() {
    return files;
  }

  public List<Folder> getFolders() {
    return folders;
  }
}
