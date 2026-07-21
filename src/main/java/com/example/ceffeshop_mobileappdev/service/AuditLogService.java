package com.example.ceffeshop_mobileappdev.service;

import com.example.ceffeshop_mobileappdev.entity.AuditLog;
import com.example.ceffeshop_mobileappdev.repository.AuditLogRepository;
import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Ghi nhật ký thay đổi hệ thống (AuditLogs). Phạm vi Phase 1: chỉ áp dụng ở một số điểm ghi
 * nhạy cảm nhất (Branch, Coupon, tạo tài khoản, duyệt phiếu kiểm kê) — KHÔNG phủ hết 26 entity,
 * có thể mở rộng bằng AOP sau. Không bao giờ ném lỗi ra ngoài — ghi log là "best effort",
 * không được làm hỏng luồng nghiệp vụ chính nếu thất bại.
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private static final Logger LOG = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Transactional
    public void log(String tableName, String action, Integer recordId, Object oldData, Object newData) {
        try {
            AuditLog entry = new AuditLog();
            entry.setTableName(tableName);
            entry.setAction(action);
            entry.setRecordID(recordId);
            entry.setOldData(oldData != null ? objectMapper.writeValueAsString(oldData) : null);
            entry.setNewData(newData != null ? objectMapper.writeValueAsString(newData) : null);
            entry.setChangedByUserID(SecurityUtils.getCurrentUserId().map(Long::intValue).orElse(null));
            entry.setChangedAt(Instant.now());
            auditLogRepository.save(entry);
        } catch (Exception e) {
            LOG.warn("Ghi AuditLog thất bại (bỏ qua, không chặn luồng chính): {}", e.getMessage());
        }
    }
}
