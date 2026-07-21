package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.AuditLog;
import com.example.ceffeshop_mobileappdev.repository.AuditLogRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Nhật ký thay đổi hệ thống — chỉ Admin được xem (BR-13 phạm vi quản trị toàn hệ thống). */
@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AuditLog>>> getAll(@RequestParam(required = false) String tableName) {
        List<AuditLog> logs = tableName != null
                ? auditLogRepository.findByTableName(tableName, Sort.by(Sort.Direction.DESC, "changedAt"))
                : auditLogRepository.findAll(Sort.by(Sort.Direction.DESC, "changedAt"));
        return ResponseEntity.ok(ApiResponse.success(logs, "Lấy nhật ký hệ thống thành công"));
    }
}
