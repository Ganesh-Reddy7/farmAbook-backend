package com.farmabook.farmAbook.identity.controller;

import com.farmabook.farmAbook.identity.dto.AccountCloseDTO;
import com.farmabook.farmAbook.identity.dto.PhotoDTO;
import com.farmabook.farmAbook.identity.service.UserPhotoService;
import com.farmabook.farmAbook.identity.dto.AccountUpdateDTO;
import com.farmabook.farmAbook.identity.dto.PasswordChangeDTO;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.identity.dto.AuthResponse;
import com.farmabook.farmAbook.identity.dto.LoginRequestDto;
import com.farmabook.farmAbook.identity.dto.LoginTokenDTO;
import com.farmabook.farmAbook.identity.dto.RoleAssignmentRequestDTO;
import com.farmabook.farmAbook.identity.entity.Role;
import com.farmabook.farmAbook.identity.dto.SignupRequestDTO;
import com.farmabook.farmAbook.identity.dto.SignupResponseDTO;
import com.farmabook.farmAbook.identity.dto.UserDTO;
import com.farmabook.farmAbook.identity.service.LoginService;
import com.farmabook.farmAbook.identity.service.UserService;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private UserPhotoService userPhotoService;

    @Autowired
    private LoginService loginService;


    // Register User
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<SignupResponseDTO>> registerUser(@RequestBody @Valid SignupRequestDTO userDTO) {
        SignupResponseDTO savedUser = userService.createUser(userDTO);

        return ApiResponseUtil.success(
                HttpStatus.CREATED,
                "User registered successfully",
                savedUser
        );
    }

    // Login User
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@RequestBody @Valid LoginRequestDto req) {
        AuthResponse authResponse = userService.login(req.getPhone(), req.getPassword());
        return ApiResponseUtil.success("Login successful", authResponse);
    }

    @PostMapping("/users/me/roles")
    public ResponseEntity<ApiResponse<SignupResponseDTO>> addMyRole(
            @AuthenticationPrincipal UUID userId, // resolved from JWT — never trust a client-supplied id here
            @RequestBody @Valid RoleAssignmentRequestDTO request) {

        if (Role.isStaff(request.getRoleType())) {
            throw new AccessDeniedException("Cannot self-assign a staff role");
        }

        SignupResponseDTO result = userService.assignRoleToUser(userId, request.getRoleType());
        return ApiResponseUtil.success("Role added successfully", result);
    }

    // Get all users
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<SignupResponseDTO>>> getAllUsers() {
        List<SignupResponseDTO> users = userService.getAllUsers();

        return ApiResponseUtil.success(
                "Users fetched successfully",
                users
        );
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<SignupResponseDTO>> getMyAccount(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Account fetched successfully", userService.getMyAccount(userId));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<SignupResponseDTO>> updateMyAccount(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid AccountUpdateDTO request) {
        return ApiResponseUtil.success("Account updated successfully", userService.updateMyAccount(userId, request));
    }

    @PostMapping("/me/password")
    public ResponseEntity<ApiResponse<LoginTokenDTO>> changeMyPassword(
            @AuthenticationPrincipal UUID userId,
            @RequestAttribute(name = JwtAuthenticationFilter.LOGIN_ID, required = false) UUID loginId,
            @RequestBody @Valid PasswordChangeDTO request) {
        return ApiResponseUtil.success("Password changed successfully",
                new LoginTokenDTO(userService.changePassword(userId, request, loginId)));
    }

    // The app calls this once a day, so whoever uses it stays logged in
    @PostMapping("/me/login/renew")
    public ResponseEntity<ApiResponse<LoginTokenDTO>> renewMyLogin(
            @AuthenticationPrincipal UUID userId,
            @RequestAttribute(name = JwtAuthenticationFilter.LOGIN_ID, required = false) UUID loginId) {
        return ApiResponseUtil.success("Login renewed", new LoginTokenDTO(loginService.renew(userId, loginId)));
    }

    // Ends only the login of this phone
    @PostMapping("/me/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal UUID userId,
            @RequestAttribute(name = JwtAuthenticationFilter.LOGIN_ID, required = false) UUID loginId) {
        loginService.end(loginId);
        return ApiResponseUtil.success("Logged out", null);
    }

    // The response is null when there is no photo
    @GetMapping("/me/photo")
    public ResponseEntity<ApiResponse<PhotoDTO>> getMyPhoto(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Photo fetched successfully", userPhotoService.getPhoto(userId));
    }

    @PutMapping("/me/photo")
    public ResponseEntity<ApiResponse<Void>> saveMyPhoto(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid PhotoDTO request) {
        if (!userPhotoService.savePhoto(userId, request.getImage())) {
            return ApiResponseUtil.error(HttpStatus.BAD_REQUEST, "Please choose a JPEG or PNG picture", null);
        }
        return ApiResponseUtil.success("Photo saved successfully", null);
    }

    @DeleteMapping("/me/photo")
    public ResponseEntity<ApiResponse<Void>> deleteMyPhoto(@AuthenticationPrincipal UUID userId) {
        userPhotoService.deletePhoto(userId);
        return ApiResponseUtil.success("Photo removed successfully", null);
    }

    @PostMapping("/me/close")
    public ResponseEntity<ApiResponse<Void>> closeMyAccount(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid AccountCloseDTO request) {
        userService.closeAccount(userId, request.getPassword());
        return ApiResponseUtil.success("Account closed successfully", null);
    }

    // Get user by ID
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or #id == authentication.principal")
    public ResponseEntity<ApiResponse<SignupResponseDTO>> getUserById(@PathVariable UUID id) {
        SignupResponseDTO user = userService.getUserById(id);

        return ApiResponseUtil.success(
                "User fetched successfully",
                user
        );
    }

    // Update user role
//    @PutMapping("/{id}/role")
//    public ResponseEntity<ApiResponse<UserDTO>> updateUserRole(
//            @PathVariable Long id,
//            @RequestParam String role
//    ) {
//        UserDTO updated = userService.updateUserRole(id, role);
//
//        return ApiResponseUtil.success(
//                "User role updated successfully",
//                updated
//        );
//    }


    // Delete user
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> deleteUser(@PathVariable UUID id) {
        userService.deleteUser(id);

        return ApiResponseUtil.success(
                "User deleted successfully",
                "OK"
        );
    }
}
