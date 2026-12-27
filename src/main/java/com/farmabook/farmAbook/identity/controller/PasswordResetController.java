package com.farmabook.farmAbook.identity.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.identity.dto.AdminResetCodeDTO;
import com.farmabook.farmAbook.identity.dto.PasswordResetDTO;
import com.farmabook.farmAbook.identity.dto.ResetCodeRequestDTO;
import com.farmabook.farmAbook.identity.service.PasswordResetService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/password-reset")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    /** Public. The answer does not tell whether the phone number is registered. */
    @PostMapping("/request")
    public ResponseEntity<ApiResponse<Void>> requestCode(@RequestBody @Valid ResetCodeRequestDTO request) {
        passwordResetService.requestCode(request.phone());
        return ApiResponseUtil.success("If the number is registered, a code was sent to its email", null);
    }

    /** Public. The code proves who it is. */
    @PostMapping
    public ResponseEntity<ApiResponse<Void>> resetPassword(@RequestBody @Valid PasswordResetDTO request) {
        passwordResetService.resetPassword(request.getPhone(), request.getCode(), request.getNewPassword());
        return ApiResponseUtil.success("Password changed successfully", null);
    }

    @PostMapping("/admin-code")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminResetCodeDTO>> createCode(
            @AuthenticationPrincipal UUID adminId, @RequestBody @Valid ResetCodeRequestDTO request) {
        return ApiResponseUtil.success("Code created successfully",
                passwordResetService.createByAdmin(adminId, request.phone()));
    }
}
