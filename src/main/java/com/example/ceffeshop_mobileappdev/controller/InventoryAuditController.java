package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.*;
import com.example.ceffeshop_mobileappdev.repository.*;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.example.ceffeshop_mobileappdev.service.AuditLogService;
import com.example.ceffeshop_mobileappdev.service.InventoryAuditQueryService;
import com.example.ceffeshop_mobileappdev.service.OrderStatusConstants;
import com.example.ceffeshop_mobileappdev.service.criteria.InventoryAuditCriteria;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.InventoryAuditDTO;
import com.example.ceffeshop_mobileappdev.service.dto.InventoryAuditDetailDTO;
import com.example.ceffeshop_mobileappdev.service.dto.request.CreateInventoryAuditRequest;
import com.example.ceffeshop_mobileappdev.service.dto.request.UpdateAuditDetailsRequest;
import com.example.ceffeshop_mobileappdev.service.mapper.InventoryAuditMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * UC-MGR-01 Branch Inventory Audit (mục 3.5.1 SRS) — phiếu kiểm kê kho, khác với
 * {@link BranchInventoryController} (tồn kho hiện tại). Chỉ Manager/Admin được thao tác.
 */
@RestController
@RequestMapping("/api/inventory-audits")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
public class InventoryAuditController {

    private final InventoryAuditRepository inventoryAuditRepository;
    private final InventoryAuditDetailRepository inventoryAuditDetailRepository;
    private final InventoryAuditMapper inventoryAuditMapper;
    private final InventoryAuditQueryService inventoryAuditQueryService;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final BranchInventoryRepository branchInventoryRepository;
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<InventoryAuditDTO>>> getAll(InventoryAuditCriteria criteria) {
        List<InventoryAuditDTO> audits = inventoryAuditQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(audits, "Lấy danh sách phiếu kiểm kê thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Object>> getOne(@PathVariable Integer id) {
        InventoryAudit audit = inventoryAuditRepository.findById(id).orElse(null);
        if (audit == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy phiếu kiểm kê"));
        }
        InventoryAuditDTO header = inventoryAuditMapper.toDto(audit);
        List<InventoryAuditDetailDTO> details = toDetailDTOs(inventoryAuditDetailRepository.findById_AuditID(id));
        return ResponseEntity.ok(ApiResponse.success(
                new AuditWithDetails(header, details), "Lấy chi tiết phiếu kiểm kê thành công"));
    }

    /**
     * Tạo phiếu kiểm kê Draft mới cho 1 chi nhánh, tự động seed các dòng chi tiết từ toàn bộ
     * nguyên liệu đang có trong {@link BranchInventory} của chi nhánh đó (BR-04: SystemStock
     * read-only, lấy thẳng từ tồn kho hệ thống hiện tại).
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Object>> create(@Valid @RequestBody CreateInventoryAuditRequest request) {
        Branch branch = branchRepository.findById(request.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Chi nhánh không tồn tại"));
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));
        User manager = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại"));

        InventoryAudit audit = new InventoryAudit();
        audit.setBranchID(branch);
        audit.setManagerID(manager);
        audit.setAuditDate(Instant.now());
        audit.setStatus("Draft");
        audit.setTotalVarianceValue(BigDecimal.ZERO);
        audit.setCreatedAt(Instant.now());
        InventoryAudit savedAudit = inventoryAuditRepository.save(audit);

        List<BranchInventory> stockLines = branchInventoryRepository.findById_BranchID(branch.getId());
        for (BranchInventory stock : stockLines) {
            InventoryAuditDetail detail = new InventoryAuditDetail();
            InventoryAuditDetailId detailId = new InventoryAuditDetailId();
            detailId.setAuditID(savedAudit.getId());
            detailId.setIngredientID(stock.getIngredientID().getId());
            detail.setId(detailId);
            detail.setAuditID(savedAudit);
            detail.setIngredientID(stock.getIngredientID());
            detail.setSystemStock(stock.getCurrentStock());
            detail.setActualStock(stock.getCurrentStock());
            detail.setVariance(BigDecimal.ZERO);
            inventoryAuditDetailRepository.save(detail);
        }

        InventoryAuditDTO header = inventoryAuditMapper.toDto(savedAudit);
        List<InventoryAuditDetailDTO> details = toDetailDTOs(inventoryAuditDetailRepository.findById_AuditID(savedAudit.getId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                new AuditWithDetails(header, details), "Tạo phiếu kiểm kê thành công"));
    }

    /** Nhập số đếm thực tế + lý do chênh lệch cho từng dòng. Chỉ được sửa khi Audit còn Draft. */
    @PutMapping("/{id}/details")
    public ResponseEntity<ApiResponse<List<InventoryAuditDetailDTO>>> updateDetails(
            @PathVariable Integer id, @Valid @RequestBody UpdateAuditDetailsRequest request) {
        InventoryAudit audit = inventoryAuditRepository.findById(id).orElse(null);
        if (audit == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy phiếu kiểm kê"));
        }
        if (!"Draft".equals(audit.getStatus())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Phiếu kiểm kê đã đóng, không thể chỉnh sửa"));
        }

        for (UpdateAuditDetailsRequest.Line line : request.getLines()) {
            InventoryAuditDetailId detailId = new InventoryAuditDetailId();
            detailId.setAuditID(id);
            detailId.setIngredientID(line.getIngredientId());
            InventoryAuditDetail detail = inventoryAuditDetailRepository.findById(detailId).orElse(null);
            if (detail == null) continue;

            detail.setActualStock(line.getActualStock());
            detail.setVariance(line.getActualStock().subtract(detail.getSystemStock()));
            detail.setReasonCode(line.getReasonCode());
            detail.setNotes(line.getNotes());
            inventoryAuditDetailRepository.save(detail);
        }

        return ResponseEntity.ok(ApiResponse.success(
                toDetailDTOs(inventoryAuditDetailRepository.findById_AuditID(id)), "Cập nhật dòng kiểm kê thành công"));
    }

    /**
     * BR-01 (3.5.1): bắt buộc ReasonCode cho mọi dòng có Variance≠0. BR-02: sau Submit,
     * Audit trở nên immutable (Closed). Cập nhật tồn kho thật = ActualStock cho từng dòng.
     */
    @PutMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<InventoryAuditDTO>> submit(@PathVariable Integer id) {
        InventoryAudit audit = inventoryAuditRepository.findById(id).orElse(null);
        if (audit == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy phiếu kiểm kê"));
        }
        if (!"Draft".equals(audit.getStatus())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Phiếu kiểm kê đã được duyệt trước đó"));
        }

        List<InventoryAuditDetail> details = inventoryAuditDetailRepository.findById_AuditID(id);
        for (InventoryAuditDetail detail : details) {
            if (detail.getVariance().compareTo(BigDecimal.ZERO) != 0
                    && (detail.getReasonCode() == null || detail.getReasonCode().isBlank())) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        "Nguyên liệu \"" + detail.getIngredientID().getIngredientName()
                                + "\" có chênh lệch nhưng chưa chọn lý do (Reason Code)"));
            }
        }

        // Ghi nhận tồn kho thật + tính tổng biến động (quy đổi số lượng tuyệt đối — schema hiện
        // không có đơn giá nguyên liệu nên không quy đổi ra tiền thật được, dùng làm chỉ số tham khảo).
        BigDecimal totalVariance = BigDecimal.ZERO;
        for (InventoryAuditDetail detail : details) {
            BranchInventoryId invId = new BranchInventoryId();
            invId.setBranchID(audit.getBranchID().getId());
            invId.setIngredientID(detail.getIngredientID().getId());
            branchInventoryRepository.findById(invId).ifPresent(stock -> {
                stock.setCurrentStock(detail.getActualStock());
                stock.setUpdatedAt(Instant.now());
                branchInventoryRepository.save(stock);
            });
            totalVariance = totalVariance.add(detail.getVariance().abs());
        }

        audit.setStatus(OrderStatusConstants.AUDIT_CLOSED);
        audit.setTotalVarianceValue(totalVariance);
        InventoryAudit saved = inventoryAuditRepository.save(audit);
        InventoryAuditDTO savedDto = inventoryAuditMapper.toDto(saved);
        auditLogService.log("InventoryAudits", "UPDATE", id, null, savedDto);

        return ResponseEntity.ok(ApiResponse.success(savedDto, "Duyệt phiếu kiểm kê thành công"));
    }

    private List<InventoryAuditDetailDTO> toDetailDTOs(List<InventoryAuditDetail> entities) {
        return entities.stream().map(d -> {
            InventoryAuditDetailDTO dto = new InventoryAuditDetailDTO();
            dto.setAuditId(d.getAuditID().getId());
            dto.setIngredientId(d.getIngredientID().getId());
            dto.setIngredientName(d.getIngredientID().getIngredientName());
            dto.setUnitType(d.getIngredientID().getUnitType());
            dto.setSystemStock(d.getSystemStock());
            dto.setActualStock(d.getActualStock());
            dto.setVariance(d.getVariance());
            dto.setReasonCode(d.getReasonCode());
            dto.setNotes(d.getNotes());
            return dto;
        }).toList();
    }

    private record AuditWithDetails(InventoryAuditDTO audit, List<InventoryAuditDetailDTO> details) {}
}
