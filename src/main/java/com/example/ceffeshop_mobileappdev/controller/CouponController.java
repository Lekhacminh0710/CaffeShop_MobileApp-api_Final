package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.Coupon;
import com.example.ceffeshop_mobileappdev.repository.CouponRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.AuditLogService;
import com.example.ceffeshop_mobileappdev.service.CouponQueryService;
import com.example.ceffeshop_mobileappdev.service.CouponService;
import com.example.ceffeshop_mobileappdev.service.criteria.CouponCriteria;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.CouponDTO;
import com.example.ceffeshop_mobileappdev.service.dto.response.CouponValidationResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponRepository couponRepository;
    private final CouponService couponService;
    private final CouponQueryService couponQueryService;
    private final AuditLogService auditLogService;

    // ── CRUD quản lý coupon (UC-ADM/Manager: quản lý khuyến mãi) ─────────────

    @GetMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<List<CouponDTO>>> getAllCoupons(CouponCriteria criteria) {
        List<CouponDTO> coupons = couponQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(coupons, "Lấy danh sách coupon thành công"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<CouponDTO>> getCoupon(@PathVariable Integer id) {
        return couponService.findOne(id)
                .map(dto -> ResponseEntity.ok(ApiResponse.success(dto, "Lấy thông tin coupon thành công")))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy coupon với id: " + id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<CouponDTO>> createCoupon(@Valid @RequestBody CouponDTO dto) {
        if (dto.getId() != null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Một coupon mới không được phép có ID trước"));
        }
        if (couponRepository.findByCode(dto.getCode()).isPresent()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Mã coupon đã tồn tại"));
        }
        if (!dto.getEndDate().isAfter(dto.getStartDate())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Ngày kết thúc phải sau ngày bắt đầu"));
        }
        if (dto.getUsedCount() == null) dto.setUsedCount(0);
        if (dto.getIsActive() == null) dto.setIsActive(true);
        if (dto.getMinOrderValue() == null) dto.setMinOrderValue(BigDecimal.ZERO);
        CouponDTO result = couponService.save(dto);
        auditLogService.log("Coupons", "INSERT", result.getId(), null, result);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result, "Tạo coupon mới thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<CouponDTO>> updateCoupon(@PathVariable Integer id, @Valid @RequestBody CouponDTO dto) {
        CouponDTO before = couponService.findOne(id).orElse(null);
        if (before == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy coupon với id: " + id));
        }
        dto.setId(id);
        CouponDTO result = couponService.save(dto);
        auditLogService.log("Coupons", "UPDATE", id, before, result);
        return ResponseEntity.ok(ApiResponse.success(result, "Cập nhật coupon thành công"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> deleteCoupon(@PathVariable Integer id) {
        CouponDTO before = couponService.findOne(id).orElse(null);
        if (before == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy coupon với id: " + id));
        }
        couponService.delete(id);
        auditLogService.log("Coupons", "DELETE", id, before, null);
        return ResponseEntity.ok(ApiResponse.success(null, "Xóa coupon thành công"));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<CouponValidationResult>> validateCoupon(@RequestBody Map<String, Object> body) {
        String code = (String) body.get("code");
        if (code == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Mã coupon không được trống"));
        }
        BigDecimal orderTotal = new BigDecimal(body.get("orderTotal").toString());

        return couponRepository.findByCodeAndIsActiveTrue(code)
            .map(coupon -> {
                Instant now = Instant.now();
                if (now.isBefore(coupon.getStartDate())) {
                    return ResponseEntity.ok(ApiResponse.success(
                        new CouponValidationResult(false, BigDecimal.ZERO, code, "Mã giảm giá chưa có hiệu lực"), "Mã chưa bắt đầu"));
                }
                if (now.isAfter(coupon.getEndDate())) {
                    return ResponseEntity.ok(ApiResponse.success(
                        new CouponValidationResult(false, BigDecimal.ZERO, code, "Mã giảm giá đã hết hạn"), "Mã hết hạn"));
                }
                if (coupon.getUsedCount() >= coupon.getUsageLimit()) {
                    return ResponseEntity.ok(ApiResponse.success(
                        new CouponValidationResult(false, BigDecimal.ZERO, code, "Mã giảm giá đã hết lượt sử dụng"), "Mã hết lượt"));
                }
                if (orderTotal.compareTo(coupon.getMinOrderValue()) < 0) {
                    return ResponseEntity.ok(ApiResponse.success(
                        new CouponValidationResult(false, BigDecimal.ZERO, code,
                            "Đơn hàng tối thiểu phải đạt " + coupon.getMinOrderValue().toPlainString() + "đ"), "Chưa đạt giá trị đơn tối thiểu"));
                }

                BigDecimal discount;
                if ("Percentage".equalsIgnoreCase(coupon.getDiscountType())) {
                    discount = orderTotal.multiply(coupon.getDiscountValue()).divide(BigDecimal.valueOf(100));
                    if (coupon.getMaxDiscountAmount() != null) {
                        discount = discount.min(coupon.getMaxDiscountAmount());
                    }
                } else {
                    discount = coupon.getDiscountValue();
                }

                return ResponseEntity.ok(ApiResponse.success(
                    new CouponValidationResult(true, discount, code, "Áp dụng mã giảm giá thành công"), "Mã hợp lệ"));
            })
            .orElseGet(() -> ResponseEntity.ok(ApiResponse.success(
                new CouponValidationResult(false, BigDecimal.ZERO, code, "Mã giảm giá không tồn tại hoặc đã bị vô hiệu hóa"), "Mã không tồn tại")));
    }
}
