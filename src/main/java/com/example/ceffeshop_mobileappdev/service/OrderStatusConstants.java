package com.example.ceffeshop_mobileappdev.service;

import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Constants and utility methods for order status, payment status,
 * fulfillment modes, and payment methods.
 */
public final class OrderStatusConstants {

    // ── Order Statuses ──────────────────────────────────────────────
    public static final String PENDING    = "Pending";
    public static final String CONFIRMED  = "Confirmed";
    public static final String PREPARING  = "Preparing";
    public static final String READY      = "Ready";
    public static final String COMPLETED  = "Completed";
    public static final String CANCELLED  = "Cancelled";

    // ── Payment Statuses ────────────────────────────────────────────
    public static final String UNPAID = "Unpaid";
    public static final String PAID   = "Paid";

    // ── Shift Statuses (UC-POS-01) ───────────────────────────────────
    public static final String SHIFT_OPEN   = "Open";
    public static final String SHIFT_CLOSED = "Closed";

    // ── Inventory Audit Statuses (UC-MGR-01) ─────────────────────────
    public static final String AUDIT_DRAFT  = "Draft";
    public static final String AUDIT_CLOSED = "Closed";

    // ── Fulfillment Modes ───────────────────────────────────────────
    public static final String DINE_IN  = "Dine-in";
    public static final String TAKEAWAY = "Takeaway";
    public static final String DELIVERY = "Delivery";

    // ── Payment Methods ─────────────────────────────────────────────
    public static final String CASH         = "Cash";
    public static final String CREDIT_CARD  = "Credit Card";
    public static final String MOMO         = "MoMo";
    public static final String ZALO_PAY     = "ZaloPay";
    public static final String BANK_TRANSFER = "Bank Transfer";
    public static final String PAYOS        = "PayOS";

    // ── Lookup maps (case-insensitive key → canonical value) ───────
    private static final Map<String, String> STATUS_MAP = Map.ofEntries(
        Map.entry("pending",    PENDING),
        Map.entry("confirmed",  CONFIRMED),
        Map.entry("preparing",  PREPARING),
        Map.entry("brewing",    PREPARING),
        Map.entry("in_progress", PREPARING),
        Map.entry("ready",      READY),
        Map.entry("completed",  COMPLETED),
        Map.entry("served",     COMPLETED),
        Map.entry("cancelled",  CANCELLED),
        Map.entry("canceled",   CANCELLED)
    );

    private static final Map<String, String> PAYMENT_STATUS_MAP = Map.of(
        "unpaid", UNPAID,
        "paid",   PAID
    );

    private static final Map<String, String> FULFILLMENT_MAP = Map.of(
        "dine-in",   DINE_IN,
        "dinein",    DINE_IN,
        "dine_in",   DINE_IN,
        "takeaway",  TAKEAWAY,
        "take-away", TAKEAWAY,
        "delivery",  DELIVERY
    );

    private static final Map<String, String> PAYMENT_METHOD_MAP = Map.ofEntries(
        Map.entry("cash",            CASH),
        Map.entry("credit card",     CREDIT_CARD),
        Map.entry("creditcard",      CREDIT_CARD),
        Map.entry("credit_card",     CREDIT_CARD),
        Map.entry("momo",            MOMO),
        Map.entry("zalopay",         ZALO_PAY),
        Map.entry("zalo_pay",        ZALO_PAY),
        Map.entry("bank transfer",   BANK_TRANSFER),
        Map.entry("banktransfer",    BANK_TRANSFER),
        Map.entry("bank_transfer",   BANK_TRANSFER),
        Map.entry("payos",           PAYOS)
    );

    // ── Role-specific transition maps ─────────────────────────────
    // Cashier: xác nhận đơn, pha chế & hoàn tất đơn
    private static final Map<String, Set<String>> CASHIER_TRANSITIONS = Map.of(
        PENDING,   Set.of(CONFIRMED, PREPARING, READY, COMPLETED, CANCELLED),
        CONFIRMED, Set.of(PREPARING, READY, COMPLETED, CANCELLED),
        PREPARING, Set.of(READY, COMPLETED, CANCELLED),
        READY,     Set.of(COMPLETED, CANCELLED),
        COMPLETED, Set.of(),
        CANCELLED, Set.of()
    );

    // Barista: pha chế, sẵn sàng & hoàn tất đơn
    private static final Map<String, Set<String>> BARISTA_TRANSITIONS = Map.of(
        PENDING,   Set.of(CONFIRMED, PREPARING, READY, COMPLETED, CANCELLED),
        CONFIRMED, Set.of(PREPARING, READY, COMPLETED, CANCELLED),
        PREPARING, Set.of(READY, COMPLETED, CANCELLED),
        READY,     Set.of(COMPLETED, CANCELLED),
        COMPLETED, Set.of(),
        CANCELLED, Set.of()
    );

    // Waiter: giao món & hoàn tất đơn
    private static final Map<String, Set<String>> WAITER_TRANSITIONS = Map.of(
        PENDING,   Set.of(CONFIRMED, PREPARING, READY, COMPLETED, CANCELLED),
        CONFIRMED, Set.of(PREPARING, READY, COMPLETED, CANCELLED),
        PREPARING, Set.of(READY, COMPLETED, CANCELLED),
        READY,     Set.of(COMPLETED, CANCELLED),
        COMPLETED, Set.of(),
        CANCELLED, Set.of()
    );

    // Manager & Admin: toàn quyền chuyển trạng thái
    private static final Map<String, Set<String>> MANAGER_TRANSITIONS = Map.of(
        PENDING,   Set.of(CONFIRMED, PREPARING, READY, COMPLETED, CANCELLED),
        CONFIRMED, Set.of(PREPARING, READY, COMPLETED, CANCELLED),
        PREPARING, Set.of(READY, COMPLETED, CANCELLED),
        READY,     Set.of(COMPLETED, CANCELLED),
        COMPLETED, Set.of(),
        CANCELLED, Set.of()
    );

    // Customer: chỉ được hủy đơn khi đang chờ xác nhận
    private static final Map<String, Set<String>> CUSTOMER_TRANSITIONS = Map.of(
        PENDING,   Set.of(CANCELLED),
        CONFIRMED, Set.of(),
        PREPARING, Set.of(),
        READY,     Set.of(),
        COMPLETED, Set.of(),
        CANCELLED, Set.of()
    );

    private OrderStatusConstants() {}

    // ── Public helpers ──────────────────────────────────────────────

    /**
     * Normalize an order-status string to its canonical form.
     * Returns {@code null} when the input is unrecognised.
     */
    public static String normalize(String status) {
        if (status == null) return null;
        String key = status.trim().toLowerCase();
        // Check order statuses first, then payment statuses
        String result = STATUS_MAP.get(key);
        if (result != null) return result;
        return PAYMENT_STATUS_MAP.get(key);
    }

    /**
     * Normalize a fulfillment-mode string (e.g. "dine-in", "TAKEAWAY").
     * Returns the original value when unrecognised.
     */
    public static String normalizeFulfillmentMode(String mode) {
        if (mode == null) return DINE_IN;
        String mapped = FULFILLMENT_MAP.get(mode.trim().toLowerCase());
        return mapped != null ? mapped : mode;
    }

    /**
     * Normalize a payment-method string (e.g. "credit_card", "MoMo").
     * Returns the original value when unrecognised.
     */
    public static String normalizePaymentMethod(String method) {
        if (method == null) return CASH;
        String mapped = PAYMENT_METHOD_MAP.get(method.trim().toLowerCase());
        return mapped != null ? mapped : method;
    }

    /**
     * Check whether the transition from {@code currentStatus} to
     * {@code newStatus} is allowed for the given set of authority strings.
     * Mỗi role có bảng chuyển trạng thái riêng. Nếu user có nhiều role,
     * chỉ cần 1 role cho phép là được.
     */
    public static boolean isValidTransition(String currentStatus, String newStatus, Set<String> authorities) {
        String from = normalize(currentStatus);
        String to   = normalize(newStatus);
        if (from == null || to == null) return false;

        // Gộp tất cả trạng thái được phép từ mọi role mà user có
        Set<String> allAllowed = new HashSet<>();

        if (authorities.contains(AuthoritiesConstants.ADMIN)
                || authorities.contains(AuthoritiesConstants.MANAGER)) {
            Set<String> s = MANAGER_TRANSITIONS.get(from);
            if (s != null) allAllowed.addAll(s);
        }
        if (authorities.contains(AuthoritiesConstants.CASHIER)) {
            Set<String> s = CASHIER_TRANSITIONS.get(from);
            if (s != null) allAllowed.addAll(s);
        }
        if (authorities.contains(AuthoritiesConstants.BARISTA)) {
            Set<String> s = BARISTA_TRANSITIONS.get(from);
            if (s != null) allAllowed.addAll(s);
        }
        if (authorities.contains(AuthoritiesConstants.WAITER)) {
            Set<String> s = WAITER_TRANSITIONS.get(from);
            if (s != null) allAllowed.addAll(s);
        }
        if (authorities.contains(AuthoritiesConstants.CUSTOMER)) {
            Set<String> s = CUSTOMER_TRANSITIONS.get(from);
            if (s != null) allAllowed.addAll(s);
        }

        return allAllowed.contains(to);
    }

    /**
     * UC-POS-07 "Cancel Order & Refund" — Cashier/Manager/Admin có thể hủy đơn ở bất kỳ trạng thái
     * nào TRƯỚC Completed. Dùng riêng cho endpoint {@code PUT /{orderId}/cancel} (khác với transition
     * chung ở trên vì đây là hành động "hủy khẩn" không đi theo hàng đợi trạng thái tuần tự).
     */
    public static boolean canStaffCancel(String currentStatus, Set<String> authorities) {
        String from = normalize(currentStatus);
        if (from == null || COMPLETED.equals(from) || CANCELLED.equals(from)) return false;
        return authorities.contains(AuthoritiesConstants.CASHIER)
            || authorities.contains(AuthoritiesConstants.MANAGER)
            || authorities.contains(AuthoritiesConstants.ADMIN);
    }
}
