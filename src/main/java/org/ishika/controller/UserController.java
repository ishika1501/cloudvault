
package org.ishika.controller;

import jakarta.validation.Valid;
import org.ishika.request.LoginRequest;
import org.ishika.request.UserRequest;
import org.ishika.response.LoginResponse;
import org.ishika.response.UserResponse;
import org.ishika.security.CurrentUserService;
import org.ishika.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RequestMapping("/users")
@RestController
public class UserController {

  @Autowired
  UserService userService;

  @Autowired
  CurrentUserService currentUserService;

  @PostMapping
  public UserResponse createUser(@Valid @RequestBody UserRequest userRequest) {
    return userService.createUser(userRequest);
  }

  @GetMapping("/me")
  public UserResponse getCurrentUser() {
    UUID userId = currentUserService.getCurrentUserId();
    return userService.getUserById(userId);
  }

  @PutMapping("/me")
  public UserResponse updateCurrentUser(@RequestBody UserRequest request) {
    UUID userId = currentUserService.getCurrentUserId();
    return userService.updateUser(userId, request);
  }

  @DeleteMapping("/me")
  public ResponseEntity<Void> deleteCurrentUser() {
    UUID userId = currentUserService.getCurrentUserId();
    userService.deleteUser(userId);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request) {
    return userService.login(request);
  }
}
