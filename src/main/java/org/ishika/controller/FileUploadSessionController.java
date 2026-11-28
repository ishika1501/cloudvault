package org.ishika.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.ishika.model.FileUploadSession;
import org.ishika.request.FileUploadSessionRequest;
import org.ishika.response.UploadedPartResponse;
import org.ishika.security.CurrentUserService;
import org.ishika.service.FileUploadSessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import software.amazon.awssdk.services.s3.model.Part;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/file/upload-sessions")
public class FileUploadSessionController {

  private final FileUploadSessionService fileUploadSessionService;
  private final CurrentUserService currentUserService;

  @PostMapping("/initiate")
  public ResponseEntity<FileUploadSession> initiateUpload(@Valid @RequestBody FileUploadSessionRequest request) {
    final FileUploadSession fileUploadSession = fileUploadSessionService.initiateFileUploadSession(request,
        currentUserService.getCurrentUserId());
    return ResponseEntity.status(HttpStatus.CREATED).body(fileUploadSession);
  }

  @PostMapping("/{sessionId}/parts/{partNumber}")
  public ResponseEntity<String> uploadPart(@PathVariable String sessionId, @PathVariable int partNumber,
      @RequestParam("chunk") MultipartFile chunk) throws IOException {
    String eTag = fileUploadSessionService.uploadPart(sessionId, partNumber, chunk.getBytes(),
        currentUserService.getCurrentUserId());
    return ResponseEntity.ok(eTag);
  }

  @GetMapping("/{sessionId}/parts")
  public ResponseEntity<List<UploadedPartResponse>> getUploadedParts(@PathVariable String sessionId) {
    UUID ownerId = currentUserService.getCurrentUserId();
    List<Part> parts = fileUploadSessionService.getUploadedParts(sessionId, ownerId);
    List<UploadedPartResponse> response = parts.stream()
        .map(part -> new UploadedPartResponse(part.partNumber(), part.size(), part.eTag())).toList();

    return ResponseEntity.ok(response);
  }

  @PostMapping("/{sessionId}/complete")
  public ResponseEntity<FileUploadSession> completeUpload(@PathVariable String sessionId) {
    FileUploadSession session = fileUploadSessionService.completeUpload(sessionId,
        currentUserService.getCurrentUserId());
    return ResponseEntity.ok(session);
  }

  @DeleteMapping("/{sessionId}")
  public ResponseEntity<Void> abortUpload(@PathVariable String sessionId) {
    fileUploadSessionService.abortUpload(sessionId, currentUserService.getCurrentUserId());
    return ResponseEntity.noContent().build();
  }
}
