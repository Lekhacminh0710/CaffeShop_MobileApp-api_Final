package com.example.ceffeshop_mobileappdev.controller.auth;

import com.example.ceffeshop_mobileappdev.service.PasswordResetService;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.request.ForgotPasswordFinishRequest;
import com.example.ceffeshop_mobileappdev.service.dto.request.ForgotPasswordInitRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * UC-AUTH-03 Forgot Password (mục 3.2.3 SRS). Cả 2 endpoint đã permitAll ở SecurityConfiguration.
 */
@RestController
@RequestMapping("/api/account/reset-password")
@RequiredArgsConstructor
public class PasswordResetController {

    private static final String GENERIC_INIT_MESSAGE =
            "If an account exists for this email/phone, a password reset OTP has been sent.";

    private final PasswordResetService passwordResetService;

    @PostMapping("/init")
    public ResponseEntity<ApiResponse<Void>> init(@Valid @RequestBody ForgotPasswordInitRequest request) {
        try {
            passwordResetService.initReset(request.getIdentifier());
        } catch (IllegalStateException rateLimited) {
            // BR-02: cooldown 60s — báo rõ cho người dùng thay vì im lặng.
            return ResponseEntity.ok(ApiResponse.error(rateLimited.getMessage()));
        }
        // BR-01: luôn trả về thành công chung chung, không tiết lộ tài khoản có tồn tại hay không.
        return ResponseEntity.ok(ApiResponse.success(null, GENERIC_INIT_MESSAGE));
    }

    @PostMapping("/finish")
    public ResponseEntity<ApiResponse<Void>> finish(@Valid @RequestBody ForgotPasswordFinishRequest request) {
        try {
            passwordResetService.finishReset(request.getIdentifier(), request.getOtpCode(), request.getNewPassword());
            return ResponseEntity.ok(ApiResponse.success(null, "Password reset successfully. Please log in."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
