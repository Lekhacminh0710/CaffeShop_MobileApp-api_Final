package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.Customer;
import com.example.ceffeshop_mobileappdev.entity.CustomerReview;
import com.example.ceffeshop_mobileappdev.entity.Order;
import com.example.ceffeshop_mobileappdev.repository.CustomerRepository;
import com.example.ceffeshop_mobileappdev.repository.CustomerReviewRepository;
import com.example.ceffeshop_mobileappdev.repository.OrderRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.example.ceffeshop_mobileappdev.service.OrderStatusConstants;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.CustomerReviewDTO;
import com.example.ceffeshop_mobileappdev.service.mapper.CustomerReviewMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * Đánh giá đơn hàng (BR-14): khách chỉ được review 1 lần cho 1 đơn đã Completed.
 * Screen "Review" — mục 3.1.2 Screen Descriptions dòng 11.
 */
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class CustomerReviewController {

    private final CustomerReviewRepository customerReviewRepository;
    private final CustomerReviewMapper customerReviewMapper;
    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;

    @PostMapping
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.CUSTOMER + "')")
    public ResponseEntity<ApiResponse<CustomerReviewDTO>> createReview(@Valid @RequestBody CustomerReviewDTO request) {
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));
        Customer customer = customerRepository.findByUserID_Id(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy dữ liệu khách hàng"));

        Order order = orderRepository.findById(request.getOrderId()).orElse(null);
        if (order == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Không tìm thấy đơn hàng"));
        }
        boolean isOwner = order.getCustomerID() != null && order.getCustomerID().getId().equals(customer.getId());
        if (!isOwner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Bạn không có quyền đánh giá đơn hàng này"));
        }
        // BR-14: chỉ được review khi Order status = Completed.
        if (!OrderStatusConstants.COMPLETED.equals(OrderStatusConstants.normalize(order.getOrderStatus()))) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Chỉ có thể đánh giá đơn hàng đã hoàn tất"));
        }
        if (customerReviewRepository.findByOrderID_Id(order.getId()).isPresent()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Đơn hàng này đã được đánh giá trước đó"));
        }

        CustomerReview review = new CustomerReview();
        review.setCustomerID(customer);
        review.setOrderID(order);
        review.setRating(request.getRating());
        review.setComments(request.getComments());
        review.setCreatedAt(Instant.now());
        CustomerReview saved = customerReviewRepository.save(review);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(customerReviewMapper.toDto(saved), "Cảm ơn bạn đã đánh giá đơn hàng!"));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ApiResponse<CustomerReviewDTO>> getByOrder(@PathVariable Integer orderId) {
        return customerReviewRepository.findByOrderID_Id(orderId)
                .map(review -> ResponseEntity.ok(ApiResponse.success(customerReviewMapper.toDto(review), "Lấy đánh giá thành công")))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Đơn hàng chưa có đánh giá")));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.CUSTOMER + "')")
    public ResponseEntity<ApiResponse<List<CustomerReviewDTO>>> getMyReviews() {
        Integer userId = SecurityUtils.getCurrentUserId().map(Long::intValue)
                .orElseThrow(() -> new IllegalStateException("Không xác định được người dùng hiện tại"));
        Customer customer = customerRepository.findByUserID_Id(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy dữ liệu khách hàng"));
        List<CustomerReviewDTO> reviews = customerReviewRepository
                .findByCustomerID_Id(customer.getId(), Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream().map(customerReviewMapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success(reviews, "Lấy danh sách đánh giá của bạn thành công"));
    }

    @GetMapping("/branch/{branchId}")
    public ResponseEntity<ApiResponse<List<CustomerReviewDTO>>> getByBranch(@PathVariable Integer branchId) {
        List<CustomerReviewDTO> reviews = customerReviewRepository
                .findByOrderID_BranchID_Id(branchId, Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream().map(customerReviewMapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success(reviews, "Lấy đánh giá theo chi nhánh thành công"));
    }
}
