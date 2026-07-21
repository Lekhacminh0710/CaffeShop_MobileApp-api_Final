package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.*;
import com.example.ceffeshop_mobileappdev.repository.*;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.security.SecurityUtils;
import com.example.ceffeshop_mobileappdev.service.OrderStatusConstants;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.OrderDTO;
import com.example.ceffeshop_mobileappdev.service.dto.OrderItemDTO;
import com.example.ceffeshop_mobileappdev.service.dto.OrderStatusUpdateDTO;
import com.example.ceffeshop_mobileappdev.service.dto.request.PlaceOrderRequest;
import com.example.ceffeshop_mobileappdev.service.dto.response.PlaceOrderResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/mobile/orders")
@RequiredArgsConstructor
public class MobileOrderController {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderItemCustomizationRepository orderItemCustomizationRepository;
    private final CustomerRepository customerRepository;
    private final CouponRepository couponRepository;
    private final MenuItemRepository menuItemRepository;
    private final CustomizationOptionRepository customizationOptionRepository;
    private final BranchRepository branchRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final UserRepository userRepository;
    private final RecipeRepository recipeRepository;
    private final BranchInventoryRepository branchInventoryRepository;
    private final BranchMenuItemRepository branchMenuItemRepository;
    private final ShiftRepository shiftRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private static Set<String> currentAuthorities() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) return Set.of();
        Set<String> authorities = new HashSet<>();
        for (GrantedAuthority a : authentication.getAuthorities()) {
            authorities.add(a.getAuthority());
        }
        return authorities;
    }

    @PostMapping("/place")
    public ResponseEntity<ApiResponse<PlaceOrderResponse>> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new RuntimeException("Chưa đăng nhập"));
        Set<String> authorities = currentAuthorities();
        boolean isStaff = authorities.contains(AuthoritiesConstants.CASHIER)
            || authorities.contains(AuthoritiesConstants.MANAGER)
            || authorities.contains(AuthoritiesConstants.ADMIN);

        // Khách vãng lai do nhân viên (POS) tạo đơn thì không gắn Customer/loyalty của người khác.
        Customer customer = customerRepository.findByUserID_Id(userId.intValue()).orElse(null);
        if (customer == null && !isStaff) {
            throw new RuntimeException("Không tìm thấy dữ liệu khách hàng");
        }

        Branch branch = branchRepository.findById(request.getBranchId())
            .orElseThrow(() -> new RuntimeException("Chi nhánh không tồn tại"));

        BigDecimal subTotal = BigDecimal.ZERO;
        List<Map<String, Object>> itemCalculations = new ArrayList<>();

        for (PlaceOrderRequest.OrderItemRequest itemReq : request.getItems()) {
            MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy món ăn với ID: " + itemReq.getMenuItemId()));

            BigDecimal unitPrice = menuItem.getBasePrice();

            if (itemReq.getCustomizationOptionIds() != null) {
                for (Integer optionId : itemReq.getCustomizationOptionIds()) {
                    CustomizationOption option = customizationOptionRepository.findById(optionId)
                        .orElseThrow(() -> new RuntimeException("Không tìm thấy tùy chọn: " + optionId));
                    unitPrice = unitPrice.add(option.getExtraPrice());
                }
            }

            BigDecimal itemSubTotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            subTotal = subTotal.add(itemSubTotal);

            Map<String, Object> calc = new HashMap<>();
            calc.put("menuItem", menuItem);
            calc.put("unitPrice", unitPrice);
            calc.put("quantity", itemReq.getQuantity());
            calc.put("subTotal", itemSubTotal);
            calc.put("notes", itemReq.getNotes());
            calc.put("optionIds", itemReq.getCustomizationOptionIds());
            itemCalculations.add(calc);
        }

        BigDecimal vatAmount = subTotal.multiply(new BigDecimal("0.10")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subTotal.add(vatAmount);

        BigDecimal discountAmount = BigDecimal.ZERO;
        Coupon appliedCoupon = null;

        if (request.getCouponCode() != null && !request.getCouponCode().isBlank()) {
            Optional<Coupon> couponOpt = couponRepository.findByCodeAndIsActiveTrue(request.getCouponCode());
            if (couponOpt.isPresent()) {
                Coupon coupon = couponOpt.get();
                Instant now = Instant.now();
                if (!now.isBefore(coupon.getStartDate()) && !now.isAfter(coupon.getEndDate())
                        && coupon.getUsedCount() < coupon.getUsageLimit()
                        && totalAmount.compareTo(coupon.getMinOrderValue()) >= 0) {

                    if ("Percentage".equalsIgnoreCase(coupon.getDiscountType())) {
                        discountAmount = totalAmount.multiply(coupon.getDiscountValue())
                            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                        if (coupon.getMaxDiscountAmount() != null) {
                            discountAmount = discountAmount.min(coupon.getMaxDiscountAmount());
                        }
                    } else {
                        discountAmount = coupon.getDiscountValue();
                    }
                    appliedCoupon = coupon;
                }
            }
        }

        BigDecimal pointsDiscount = BigDecimal.ZERO;
        if (request.getRedeemPoints() != null && request.getRedeemPoints() > 0) {
            if (customer == null) {
                throw new RuntimeException("Đơn hàng khách vãng lai không thể đổi điểm tích lũy");
            }
            if (customer.getLoyaltyPoints() < request.getRedeemPoints()) {
                throw new RuntimeException("Bạn không đủ điểm tích lũy để đổi");
            }
            pointsDiscount = BigDecimal.valueOf(request.getRedeemPoints()).multiply(BigDecimal.valueOf(100)); // 1 điểm = 100đ
        }

        BigDecimal finalAmount = totalAmount.subtract(discountAmount).subtract(pointsDiscount).max(BigDecimal.ZERO);

        Order order = new Order();
        order.setCustomerID(customer);
        order.setBranchID(branch);
        if (isStaff) {
            order.setOrderSource("POS Counter");
            userRepository.findById(userId.intValue()).ifPresent(order::setCashierID);
            // UC-POS-01 BR-01: gắn đơn quầy vào ca (Shift) hiện đang mở của Cashier, nếu có,
            // để Shift History/đóng ca tính đúng doanh thu tiền mặt theo ca.
            shiftRepository.findFirstByCashierID_IdAndStatusOrderByStartTimeDesc(userId.intValue(), OrderStatusConstants.SHIFT_OPEN)
                .ifPresent(order::setShiftID);
        } else {
            order.setOrderSource("Mobile App");
        }
        order.setFulfillmentMode(OrderStatusConstants.normalizeFulfillmentMode(request.getFulfillmentMode()));
        order.setPaymentMethod(OrderStatusConstants.normalizePaymentMethod(request.getPaymentMethod()));
        order.setTotalAmount(totalAmount);
        order.setVATAmount(vatAmount);
        order.setDiscountAmount(discountAmount.add(pointsDiscount));
        order.setFinalAmount(finalAmount);
        order.setOrderStatus(OrderStatusConstants.PENDING);
        order.setPaymentStatus(OrderStatusConstants.UNPAID);
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        order.setOrderCode("TEMP");
        Order savedOrder = orderRepository.save(order);

        String orderCode = "CF-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
            + "-" + String.format("%04d", savedOrder.getId());
        savedOrder.setOrderCode(orderCode);
        orderRepository.save(savedOrder);

        for (Map<String, Object> calc : itemCalculations) {
            MenuItem menuItem = (MenuItem) calc.get("menuItem");
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderID(savedOrder);
            orderItem.setMenuItemID(menuItem);
            orderItem.setQuantity((Integer) calc.get("quantity"));
            orderItem.setUnitPrice((BigDecimal) calc.get("unitPrice"));
            orderItem.setSubTotal((BigDecimal) calc.get("subTotal"));
            orderItem.setNotes((String) calc.get("notes"));
            OrderItem savedItem = orderItemRepository.save(orderItem);

            @SuppressWarnings("unchecked")
            List<Integer> optionIds = (List<Integer>) calc.get("optionIds");
            if (optionIds != null) {
                for (Integer optionId : optionIds) {
                    CustomizationOption option = customizationOptionRepository.findById(optionId).orElseThrow();
                    OrderItemCustomization oic = new OrderItemCustomization();
                    OrderItemCustomizationId oicId = new OrderItemCustomizationId();
                    oicId.setOrderItemID(savedItem.getId());
                    oicId.setOptionID(option.getId());
                    oic.setId(oicId);
                    oic.setOptionPrice(option.getExtraPrice());
                    orderItemCustomizationRepository.save(oic);
                }
            }
        }

        if (appliedCoupon != null) {
            appliedCoupon.setUsedCount(appliedCoupon.getUsedCount() + 1);
            couponRepository.save(appliedCoupon);
        }

        int pointsEarned = 0;
        if (customer != null) {
            // Handle Points Redemption
            if (request.getRedeemPoints() != null && request.getRedeemPoints() > 0) {
                customer.setLoyaltyPoints(customer.getLoyaltyPoints() - request.getRedeemPoints());

                LoyaltyTransaction ltRedeem = new LoyaltyTransaction();
                ltRedeem.setCustomerID(customer);
                ltRedeem.setOrderID(savedOrder);
                ltRedeem.setPointsEarned(0);
                ltRedeem.setPointsRedeemed(request.getRedeemPoints());
                ltRedeem.setTransactionType("Redeem");
                ltRedeem.setCreatedAt(Instant.now());
                loyaltyTransactionRepository.save(ltRedeem);
            }

            // BR-02/BR-03 mục 3.3.7 (Order Tracking & Loyalty): điểm thưởng CHỈ ở trạng thái
            // "dự kiến" lúc đặt hàng (Pending) — không cộng thật vào ví, không tạo LoyaltyTransaction
            // ở đây. Điểm chỉ được cộng thật khi đơn chuyển Completed (xem completeOrderSideEffects).
            // pointsEarned dưới đây chỉ dùng để hiển thị "Earned Points (dự kiến)" trong response.
            pointsEarned = finalAmount.divide(BigDecimal.valueOf(10000), 0, RoundingMode.FLOOR).intValue();

            // Redeem điểm vẫn khấu trừ Tier ngay (điểm đã trừ thật ở trên) để phản ánh đúng hạng hiện tại.
            int pts = customer.getLoyaltyPoints();
            if (pts >= 2000) customer.setMembershipTier("Gold");
            else if (pts >= 500) customer.setMembershipTier("Silver");
            else customer.setMembershipTier("Bronze");
            customerRepository.save(customer);
        }

        PlaceOrderResponse response = new PlaceOrderResponse();
        response.setOrderId(savedOrder.getId());
        response.setOrderCode(orderCode);
        response.setOrderStatus(OrderStatusConstants.PENDING);
        response.setPaymentStatus(OrderStatusConstants.UNPAID);
        response.setTotalAmount(totalAmount);
        response.setDiscountAmount(discountAmount);
        response.setFinalAmount(finalAmount);
        response.setPointsEarned(pointsEarned);
        response.setCreatedAt(savedOrder.getCreatedAt());

        OrderStatusUpdateDTO wsEvent = new OrderStatusUpdateDTO(
            savedOrder.getId(), orderCode, OrderStatusConstants.PENDING, "Đơn hàng mới đang chờ xác nhận", Instant.now());
        messagingTemplate.convertAndSend("/topic/branch/" + branch.getId() + "/new-order", wsEvent);

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(response, "Đặt hàng thành công"));
    }

    @GetMapping("/my-orders")
    public ResponseEntity<ApiResponse<List<OrderDTO>>> getMyOrders() {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new RuntimeException("Chưa đăng nhập"));
        Customer customer = customerRepository.findByUserID_Id(userId.intValue())
            .orElseThrow(() -> new RuntimeException("Không tìm thấy khách hàng"));

        List<Order> orders = orderRepository.findByCustomerID_Id(
            customer.getId(), Sort.by(Sort.Direction.DESC, "createdAt"));

        List<OrderDTO> dtos = orders.stream().map(order -> toOrderDTO(order, false)).toList();

        return ResponseEntity.ok(ApiResponse.success(dtos, "Lấy lịch sử đơn hàng thành công"));
    }

    @GetMapping("/branch/{branchId}")
    public ResponseEntity<ApiResponse<List<OrderDTO>>> getOrdersByBranch(@PathVariable Integer branchId) {
        List<Order> orders = orderRepository.findByBranchID_Id(branchId, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<OrderDTO> dtos = orders.stream().map(order -> toOrderDTO(order, false)).toList();
        return ResponseEntity.ok(ApiResponse.success(dtos, "Lấy đơn hàng chi nhánh thành công"));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<OrderDTO>> getOrderDetail(@PathVariable Integer orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy đơn hàng"));
        }
        if (!canView(order)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Bạn không có quyền xem đơn hàng này"));
        }
        return ResponseEntity.ok(ApiResponse.success(toOrderDTO(order, true), "Lấy chi tiết đơn hàng thành công"));
    }

    @GetMapping("/{orderId}/status")
    public ResponseEntity<ApiResponse<OrderStatusUpdateDTO>> getOrderStatus(@PathVariable Integer orderId) {
        return orderRepository.findById(orderId)
            .map(order -> {
                OrderStatusUpdateDTO dto = new OrderStatusUpdateDTO(
                    order.getId(), order.getOrderCode(), order.getOrderStatus(), statusMessage(order.getOrderStatus()), order.getUpdatedAt());
                return ResponseEntity.ok(ApiResponse.success(dto, "Lấy trạng thái đơn hàng thành công"));
            })
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Không tìm thấy đơn hàng")));
    }

    @PutMapping("/{orderId}/status")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.BARISTA
        + "','" + AuthoritiesConstants.WAITER
        + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "','" + AuthoritiesConstants.CUSTOMER + "')")
    public ResponseEntity<ApiResponse<Void>> updateOrderStatus(
            @PathVariable Integer orderId,
            @RequestBody Map<String, String> body) {
        String newStatus = OrderStatusConstants.normalize(body.get("status"));
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy đơn hàng"));
        }

        Set<String> authorities = currentAuthorities();
        boolean isStaffCaller = authorities.contains(AuthoritiesConstants.CASHIER)
            || authorities.contains(AuthoritiesConstants.BARISTA)
            || authorities.contains(AuthoritiesConstants.WAITER)
            || authorities.contains(AuthoritiesConstants.MANAGER)
            || authorities.contains(AuthoritiesConstants.ADMIN);
        if (!isStaffCaller && authorities.contains(AuthoritiesConstants.CUSTOMER)) {
            Long userId = SecurityUtils.getCurrentUserId().orElse(null);
            boolean isOwner = order.getCustomerID() != null && order.getCustomerID().getUserID() != null
                && order.getCustomerID().getUserID().getId().longValue() == (userId == null ? -1L : userId);
            if (!isOwner) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Bạn không có quyền cập nhật đơn hàng này"));
            }
        }

        if (!OrderStatusConstants.isValidTransition(order.getOrderStatus(), newStatus, authorities)) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                "Không thể chuyển trạng thái từ " + order.getOrderStatus() + " sang " + newStatus + " với quyền hiện tại"));
        }

        order.setOrderStatus(newStatus);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        if (OrderStatusConstants.COMPLETED.equals(newStatus)) {
            completeOrderSideEffects(order);
        } else if (OrderStatusConstants.CANCELLED.equals(newStatus)) {
            cancelOrderSideEffects(order);
        }

        String msg = statusMessage(newStatus);
        OrderStatusUpdateDTO wsEvent = new OrderStatusUpdateDTO(orderId, order.getOrderCode(), newStatus, msg, Instant.now());
        messagingTemplate.convertAndSend("/topic/order/" + orderId, wsEvent);
        messagingTemplate.convertAndSend("/topic/branch/" + order.getBranchID().getId() + "/order-updates", wsEvent);

        return ResponseEntity.ok(ApiResponse.<Void>success(null, "Cập nhật trạng thái thành công"));
    }

    /**
     * UC-POS-07 "Cancel Order & Refund" (Cashier/Manager/Admin) — hủy đơn ở bất kỳ trạng thái nào
     * trước Completed, khác endpoint {@code /status} ở chỗ cho phép hủy "khẩn" không theo hàng đợi
     * tuần tự và ghi kèm lý do hoàn tiền.
     */
    @PutMapping("/{orderId}/cancel")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER
        + "','" + AuthoritiesConstants.ADMIN + "','" + AuthoritiesConstants.CUSTOMER + "')")
    public ResponseEntity<ApiResponse<Void>> cancelOrder(
            @PathVariable Integer orderId,
            @RequestBody(required = false) Map<String, String> body) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy đơn hàng"));
        }
        String currentStatus = OrderStatusConstants.normalize(order.getOrderStatus());
        if (OrderStatusConstants.COMPLETED.equals(currentStatus) || OrderStatusConstants.CANCELLED.equals(currentStatus)) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Đơn hàng đã hoàn tất hoặc đã hủy trước đó"));
        }

        Set<String> authorities = currentAuthorities();
        boolean staffAllowed = OrderStatusConstants.canStaffCancel(currentStatus, authorities);
        boolean customerAllowed = false;
        if (!staffAllowed && authorities.contains(AuthoritiesConstants.CUSTOMER)) {
            Long userId = SecurityUtils.getCurrentUserId().orElse(null);
            boolean isOwner = order.getCustomerID() != null && order.getCustomerID().getUserID() != null
                && order.getCustomerID().getUserID().getId().longValue() == (userId == null ? -1L : userId);
            customerAllowed = isOwner && OrderStatusConstants.PENDING.equals(currentStatus);
        }
        if (!staffAllowed && !customerAllowed) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Bạn không có quyền hủy đơn hàng này"));
        }

        String reason = body != null ? body.get("reason") : null;
        order.setOrderStatus(OrderStatusConstants.CANCELLED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        cancelOrderSideEffects(order);

        String msg = reason != null && !reason.isBlank()
            ? "Đơn hàng đã bị hủy: " + reason
            : statusMessage(OrderStatusConstants.CANCELLED);
        OrderStatusUpdateDTO wsEvent = new OrderStatusUpdateDTO(orderId, order.getOrderCode(), OrderStatusConstants.CANCELLED, msg, Instant.now());
        messagingTemplate.convertAndSend("/topic/order/" + orderId, wsEvent);
        messagingTemplate.convertAndSend("/topic/branch/" + order.getBranchID().getId() + "/order-updates", wsEvent);

        return ResponseEntity.ok(ApiResponse.<Void>success(null, "Hủy đơn hàng thành công"));
    }

    /**
     * BR-02 mục 3.5.2 (Global Menu & Recipe Blueprint): khi Order Completed, trừ nguyên liệu
     * = Quantity đơn hàng × StandardQuantity (Recipe). Nếu CurrentStock sau khi trừ < SafeThreshold
     * thì ẩn món khỏi chi nhánh (BranchMenuItem.IsAvailable=false).
     * BR-02 mục 3.3.7 (Order Tracking & Loyalty): cộng điểm thưởng CHÍNH THỨC khi Completed
     * (1 điểm = 10.000đ trên FinalAmount đã thanh toán).
     */
    private void completeOrderSideEffects(Order order) {
        Integer branchId = order.getBranchID().getId();
        List<OrderItem> items = orderItemRepository.findByOrderID_Id(order.getId());
        for (OrderItem item : items) {
            if (item.getMenuItemID() == null) continue;
            Integer menuItemId = item.getMenuItemID().getId();
            List<Recipe> recipes = recipeRepository.findById_MenuItemID(menuItemId);
            for (Recipe recipe : recipes) {
                Integer ingredientId = recipe.getIngredientID().getId();
                BranchInventoryId invId = new BranchInventoryId();
                invId.setBranchID(branchId);
                invId.setIngredientID(ingredientId);
                BranchInventory inventory = branchInventoryRepository.findById(invId).orElse(null);
                if (inventory == null) continue;

                BigDecimal consumed = recipe.getStandardQuantity().multiply(BigDecimal.valueOf(item.getQuantity()));
                BigDecimal newStock = inventory.getCurrentStock().subtract(consumed).max(BigDecimal.ZERO);
                inventory.setCurrentStock(newStock);
                inventory.setUpdatedAt(Instant.now());
                branchInventoryRepository.save(inventory);

                if (newStock.compareTo(inventory.getSafeThreshold()) < 0) {
                    BranchMenuItemId bmiId = new BranchMenuItemId();
                    bmiId.setBranchID(branchId);
                    bmiId.setMenuItemID(menuItemId);
                    branchMenuItemRepository.findById(bmiId).ifPresent(bmi -> {
                        bmi.setIsAvailable(false);
                        branchMenuItemRepository.save(bmi);
                    });
                }
            }
        }

        if (order.getCustomerID() != null) {
            Customer customer = order.getCustomerID();
            int pointsEarned = order.getFinalAmount().divide(BigDecimal.valueOf(10000), 0, RoundingMode.FLOOR).intValue();
            if (pointsEarned > 0) {
                customer.setLoyaltyPoints(customer.getLoyaltyPoints() + pointsEarned);

                LoyaltyTransaction ltEarn = new LoyaltyTransaction();
                ltEarn.setCustomerID(customer);
                ltEarn.setOrderID(order);
                ltEarn.setPointsEarned(pointsEarned);
                ltEarn.setPointsRedeemed(0);
                ltEarn.setTransactionType("Earn");
                ltEarn.setCreatedAt(Instant.now());
                loyaltyTransactionRepository.save(ltEarn);

                int pts = customer.getLoyaltyPoints();
                if (pts >= 2000) customer.setMembershipTier("Gold");
                else if (pts >= 500) customer.setMembershipTier("Silver");
                else customer.setMembershipTier("Bronze");
                customerRepository.save(customer);
            }
        }
    }

    /**
     * BR-04 mục 3.3.7: đơn Cancelled → hoàn lại điểm loyalty đã Redeem cho đơn này (nếu có).
     * Không cần rollback Earn vì từ nay Earn chỉ phát sinh lúc Completed (BR-07: đơn Cancelled
     * chưa từng bị trừ kho/cộng điểm chính thức).
     */
    private void cancelOrderSideEffects(Order order) {
        if (order.getCustomerID() == null) return;
        Customer customer = order.getCustomerID();
        List<LoyaltyTransaction> txs = loyaltyTransactionRepository.findByOrderID_Id(order.getId());
        boolean changed = false;
        for (LoyaltyTransaction tx : txs) {
            if ("Redeem".equals(tx.getTransactionType()) && tx.getPointsRedeemed() != null && tx.getPointsRedeemed() > 0) {
                customer.setLoyaltyPoints(customer.getLoyaltyPoints() + tx.getPointsRedeemed());
                changed = true;

                LoyaltyTransaction refund = new LoyaltyTransaction();
                refund.setCustomerID(customer);
                refund.setOrderID(order);
                refund.setPointsEarned(0);
                refund.setPointsRedeemed(0);
                refund.setTransactionType("RefundRollback");
                refund.setCreatedAt(Instant.now());
                loyaltyTransactionRepository.save(refund);
            }
        }
        if (changed) {
            customerRepository.save(customer);
        }
    }

    @PutMapping("/{orderId}/checkout")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.CASHIER + "','" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<OrderDTO>> checkoutOrder(
            @PathVariable Integer orderId,
            @RequestBody Map<String, String> body) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy đơn hàng"));
        }
        if (OrderStatusConstants.PAID.equals(OrderStatusConstants.normalize(order.getPaymentStatus()))) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Đơn hàng đã được thanh toán trước đó"));
        }

        String paymentMethod = body.get("paymentMethod");
        if (paymentMethod != null && !paymentMethod.isBlank()) {
            order.setPaymentMethod(OrderStatusConstants.normalizePaymentMethod(paymentMethod));
        }
        order.setPaymentStatus(OrderStatusConstants.PAID);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        OrderStatusUpdateDTO wsEvent = new OrderStatusUpdateDTO(
            orderId, order.getOrderCode(), order.getOrderStatus(), "Đơn hàng đã thanh toán", Instant.now());
        messagingTemplate.convertAndSend("/topic/branch/" + order.getBranchID().getId() + "/order-updates", wsEvent);

        return ResponseEntity.ok(ApiResponse.success(toOrderDTO(order, true), "Thanh toán thành công"));
    }

    private boolean canView(Order order) {
        Set<String> authorities = currentAuthorities();
        boolean isStaff = authorities.contains(AuthoritiesConstants.CASHIER)
            || authorities.contains(AuthoritiesConstants.BARISTA)
            || authorities.contains(AuthoritiesConstants.WAITER)
            || authorities.contains(AuthoritiesConstants.MANAGER)
            || authorities.contains(AuthoritiesConstants.ADMIN);
        if (isStaff) {
            return true;
        }
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        return userId != null && order.getCustomerID() != null && order.getCustomerID().getUserID() != null
            && order.getCustomerID().getUserID().getId().longValue() == userId;
    }

    private String statusMessage(String status) {
        String norm = OrderStatusConstants.normalize(status);
        if (norm == null) return status;
        return switch (norm) {
            case OrderStatusConstants.PENDING -> "Đơn hàng đang chờ xác nhận...";
            case OrderStatusConstants.CONFIRMED -> "Đơn hàng đã được xác nhận!";
            case OrderStatusConstants.PREPARING -> "Barista đang pha chế...";
            case OrderStatusConstants.READY -> "Đơn hàng đã sẵn sàng, vui lòng nhận món!";
            case OrderStatusConstants.COMPLETED -> "Cảm ơn bạn đã mua hàng!";
            case OrderStatusConstants.CANCELLED -> "Đơn hàng đã bị hủy.";
            default -> status;
        };
    }

    private OrderDTO toOrderDTO(Order order, boolean includeItems) {
        OrderDTO dto = new OrderDTO();
        dto.setId(order.getId());
        dto.setOrderCode(order.getOrderCode());
        dto.setCustomerId(order.getCustomerID() != null ? order.getCustomerID().getId() : null);
        dto.setBranchId(order.getBranchID().getId());
        dto.setCashierId(order.getCashierID() != null ? order.getCashierID().getId() : null);
        dto.setShiftId(order.getShiftID() != null ? order.getShiftID().getId() : null);
        dto.setOrderSource(order.getOrderSource());
        dto.setFulfillmentMode(order.getFulfillmentMode());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setVATAmount(order.getVATAmount());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setStatus(order.getOrderStatus());
        dto.setPaymentStatus(order.getPaymentStatus());
        dto.setPaymentMethod(order.getPaymentMethod());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setUpdatedAt(order.getUpdatedAt());
        if (includeItems) {
            List<OrderItemDTO> items = orderItemRepository.findByOrderID_Id(order.getId()).stream().map(item -> {
                OrderItemDTO itemDto = new OrderItemDTO();
                itemDto.setId(item.getId());
                itemDto.setOrderId(order.getId());
                itemDto.setMenuItemId(item.getMenuItemID() != null ? item.getMenuItemID().getId() : null);
                itemDto.setItemName(item.getMenuItemID() != null ? item.getMenuItemID().getItemName() : null);
                itemDto.setQuantity(item.getQuantity());
                itemDto.setUnitPrice(item.getUnitPrice());
                itemDto.setSubTotal(item.getSubTotal());
                return itemDto;
            }).toList();
            dto.setItems(items);
        }
        return dto;
    }
}
