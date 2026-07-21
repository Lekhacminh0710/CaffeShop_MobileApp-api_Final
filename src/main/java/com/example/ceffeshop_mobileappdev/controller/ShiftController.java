package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.Branch;
import com.example.ceffeshop_mobileappdev.entity.Order;
import com.example.ceffeshop_mobileappdev.entity.Shift;
import com.example.ceffeshop_mobileappdev.entity.User;
import com.example.ceffeshop_mobileappdev.repository.BranchRepository;
import com.example.ceffeshop_mobileappdev.repository.OrderRepository;
import com.example.ceffeshop_mobileappdev.repository.ShiftRepository;
import com.example.ceffeshop_mobileappdev.repository.UserRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.example.ceffeshop_mobileappdev.service.OrderStatusConstants;
import com.example.ceffeshop_mobileappdev.service.ShiftQueryService;
import com.example.ceffeshop_mobileappdev.service.criteria.ShiftCriteria;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.ShiftDTO;
import com.example.ceffeshop_mobileappdev.service.dto.request.CloseShiftRequest;
import com.example.ceffeshop_mobileappdev.service.dto.request.OpenShiftRequest;
import com.example.ceffeshop_mobileappdev.service.mapper.ShiftMapper;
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
 * UC-POS-01 (Cashier) — Mở ca / Đóng ca / Xem lịch sử ca (Shift History).
 */
@RestController
@RequestMapping("/api/shifts")
@RequiredArgsConstructor
public class ShiftController {

    private final ShiftRepository shiftRepository;
    private final ShiftMapper shiftMapper;
    private final ShiftQueryService shiftQueryService;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    @PostMapping("/open")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<ShiftDTO>> openShift(@Valid @RequestBody OpenShiftRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));

        if (shiftRepository.findFirstByCashierID_IdAndStatusOrderByStartTimeDesc(userId, OrderStatusConstants.SHIFT_OPEN).isPresent()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Bạn đang có một ca làm việc chưa đóng"));
        }
        Branch branch = branchRepository.findById(request.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Chi nhánh không tồn tại"));
        User cashier = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại"));

        Shift shift = new Shift();
        shift.setBranchID(branch);
        shift.setCashierID(cashier);
        shift.setStartTime(Instant.now());
        shift.setOpeningBalance(request.getOpeningBalance());
        shift.setStatus(OrderStatusConstants.SHIFT_OPEN);
        Shift saved = shiftRepository.save(shift);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(shiftMapper.toDto(saved), "Mở ca làm việc thành công"));
    }

    @PutMapping("/{id}/close")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<ShiftDTO>> closeShift(@PathVariable Integer id, @Valid @RequestBody CloseShiftRequest request) {
        Shift shift = shiftRepository.findById(id).orElse(null);
        if (shift == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy ca làm việc"));
        }
        if (OrderStatusConstants.SHIFT_CLOSED.equals(shift.getStatus())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Ca làm việc này đã được đóng trước đó"));
        }
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue).orElse(null);
        boolean isOwner = shift.getCashierID() != null && shift.getCashierID().getId().equals(userId);
        boolean isSupervisor = SecurityUtils.hasCurrentUserAnyOfAuthorities(AuthoritiesConstants.MANAGER, AuthoritiesConstants.ADMIN);
        if (!isOwner && !isSupervisor) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Bạn không có quyền đóng ca này"));
        }

        // BR-04 UC-POS-01: Closing Balance = số dư lý thuyết = đầu ca + tổng tiền mặt đã thu trong ca.
        List<Order> shiftOrders = orderRepository.findByShiftID_Id(id);
        BigDecimal cashCollected = shiftOrders.stream()
                .filter(o -> OrderStatusConstants.PAID.equals(OrderStatusConstants.normalize(o.getPaymentStatus())))
                .filter(o -> OrderStatusConstants.CASH.equalsIgnoreCase(o.getPaymentMethod()))
                .map(Order::getFinalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal closingBalance = shift.getOpeningBalance().add(cashCollected);

        shift.setClosingBalance(closingBalance);
        shift.setActualBalance(request.getActualBalance());
        shift.setEndTime(Instant.now());
        shift.setStatus(OrderStatusConstants.SHIFT_CLOSED);
        Shift saved = shiftRepository.save(shift);

        return ResponseEntity.ok(ApiResponse.success(shiftMapper.toDto(saved), "Đóng ca làm việc thành công"));
    }

    @GetMapping("/current")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<ShiftDTO>> currentShift() {
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));
        return shiftRepository.findFirstByCashierID_IdAndStatusOrderByStartTimeDesc(userId, OrderStatusConstants.SHIFT_OPEN)
                .map(shift -> ResponseEntity.ok(ApiResponse.success(shiftMapper.toDto(shift), "Đang có ca làm việc mở")))
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.success(null, "Chưa mở ca làm việc")));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<List<ShiftDTO>>> getAllShifts(ShiftCriteria criteria) {
        List<ShiftDTO> shifts = shiftQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(shifts, "Lấy danh sách ca làm việc thành công"));
    }
}
