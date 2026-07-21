package com.example.ceffeshop_mobileappdev.controller.auth;

import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.example.ceffeshop_mobileappdev.service.PasswordResetService;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.request.ChangePasswordRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Hành động tài khoản khi ĐÃ đăng nhập (yêu cầu JWT — path này không nằm trong permitAll). */
@RestController
@RequestMapping("/api/account")
@RequiredArgsConstructor
public class AccountController {

    private final PasswordResetService passwordResetService;

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId()
                .map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));
        try {
            passwordResetService.changePassword(userId, request.getCurrentPassword(), request.getNewPassword());
            return ResponseEntity.ok(ApiResponse.success(null, "Đổi mật khẩu thành công"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.getMessage()));
        }
    }
}
