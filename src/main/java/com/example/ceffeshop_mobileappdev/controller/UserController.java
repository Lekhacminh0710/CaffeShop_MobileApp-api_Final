package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.AuditLogService;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.UserDTO;
import com.example.ceffeshop_mobileappdev.service.UserService;
import com.example.ceffeshop_mobileappdev.service.UserQueryService;
import com.example.ceffeshop_mobileappdev.service.criteria.UserCriteria;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * BR-13: chỉ Admin có quyền tạo/sửa/khoá tài khoản Manager và Staff (Barista/Waiter/Cashier)
 * toàn hệ thống. Không xoá cứng tài khoản (giữ lịch sử audit/hoá đơn) — chỉ deactivate.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserQueryService userQueryService;
    private final AuditLogService auditLogService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<UserDTO>>> getAllUsers(UserCriteria criteria) {
        List<UserDTO> users = userQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(users, "Lấy danh sách người dùng thành công"));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<UserDTO>> createUser(@Valid @RequestBody UserDTO request) {
        UserDTO createdUser = userService.createUser(request);
        auditLogService.log("Users", "INSERT", createdUser.getId(), null, createdUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(createdUser, "Tạo người dùng mới thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<UserDTO>> updateUser(@PathVariable Integer id, @RequestBody UserDTO request) {
        try {
            UserDTO updated = userService.updateUser(id, request);
            auditLogService.log("Users", "UPDATE", id, null, updated);
            return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật người dùng thành công"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /** Khoá/mở tài khoản — thay cho xoá cứng (BR-13). Body: {"status": "Active" | "Inactive"}. */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<UserDTO>> setStatus(@PathVariable Integer id, @RequestBody StatusRequest request) {
        try {
            UserDTO updated = userService.setStatus(id, request.getStatus());
            auditLogService.log("Users", "UPDATE", id, null, updated);
            String message = "Active".equalsIgnoreCase(request.getStatus())
                    ? "Mở khóa tài khoản thành công" : "Khóa tài khoản thành công";
            return ResponseEntity.ok(ApiResponse.success(updated, message));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @Data
    public static class StatusRequest {
        private String status;
    }
}
