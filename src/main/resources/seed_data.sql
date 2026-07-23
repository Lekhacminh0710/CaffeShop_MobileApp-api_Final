-- =========================================================================
-- DATABASE RESET & FULL SEED DATA FOR SQL SERVER (CoffeeChain)
-- Kịch bản: Xóa sạch toàn bộ dữ liệu -> Reset ID -> Insert đầy đủ dữ liệu thực tế
-- (Bao gồm: Cửa hàng, Phân công chi nhánh, Danh mục, Sản phẩm, Tùy chọn, 
--  Nguyên liệu, Công thức, Tồn kho, Ca làm việc, Đơn hàng, Chi tiết đơn hàng,
--  Thanh toán, Tích điểm, Đánh giá khách hàng, Kiểm kê kho, Audit Logs...)
-- LƯU Ý: Không xoá/chèn lại 6 tài khoản hệ thống mặc định và 6 roles đã được BE tự tạo để tránh trùng lặp.
-- =========================================================================

USE CoffeeChain;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;

-- -------------------------------------------------------------------------
-- STEP 1: Tạm thời vô hiệu hóa tất cả khóa ngoại (Foreign Keys)
-- -------------------------------------------------------------------------
EXEC sp_MSforeachtable "ALTER TABLE ? NOCHECK CONSTRAINT all";
GO

-- -------------------------------------------------------------------------
-- STEP 2: Xóa sạch dữ liệu (Ngoại trừ Roles và 6 Users hệ thống mặc định)
-- -------------------------------------------------------------------------
DELETE FROM audit_logs;
DELETE FROM inventory_audit_details;
DELETE FROM inventory_audits;
DELETE FROM password_resets;
DELETE FROM payment_logs;
DELETE FROM customer_reviews;
DELETE FROM loyalty_transactions;
DELETE FROM order_item_customizations;
DELETE FROM order_items;
DELETE FROM orders;
DELETE FROM branch_inventory;
DELETE FROM recipes;
DELETE FROM ingredients;
DELETE FROM branch_menu_items;
DELETE FROM menu_item_customizations;
DELETE FROM customization_options;
DELETE FROM customization_groups;
DELETE FROM menu_items;
DELETE FROM categories;
DELETE FROM user_branches;
DELETE FROM shifts;
DELETE FROM branches;
DELETE FROM customers;
DELETE FROM coupons;

-- Chỉ xoá những users không phải 6 users hệ thống mặc định
DELETE FROM users WHERE email NOT IN (
    'admin@coffee.com',
    'manager@coffee.com',
    'cashier@coffee.com',
    'barista@coffee.com',
    'customer@coffee.com',
    'waiter@coffee.com'
);
GO

-- -------------------------------------------------------------------------
-- STEP 3: Reset các cột ID tự tăng (IDENTITY) về 0 (Ngoại trừ roles và users)
-- -------------------------------------------------------------------------
IF OBJECT_ID('customers', 'U') IS NOT NULL DBCC CHECKIDENT ('customers', RESEED, 0);
IF OBJECT_ID('branches', 'U') IS NOT NULL DBCC CHECKIDENT ('branches', RESEED, 0);
IF OBJECT_ID('categories', 'U') IS NOT NULL DBCC CHECKIDENT ('categories', RESEED, 0);
IF OBJECT_ID('menu_items', 'U') IS NOT NULL DBCC CHECKIDENT ('menu_items', RESEED, 0);
IF OBJECT_ID('customization_groups', 'U') IS NOT NULL DBCC CHECKIDENT ('customization_groups', RESEED, 0);
IF OBJECT_ID('customization_options', 'U') IS NOT NULL DBCC CHECKIDENT ('customization_options', RESEED, 0);
IF OBJECT_ID('coupons', 'U') IS NOT NULL DBCC CHECKIDENT ('coupons', RESEED, 0);
IF OBJECT_ID('orders', 'U') IS NOT NULL DBCC CHECKIDENT ('orders', RESEED, 0);
IF OBJECT_ID('order_items', 'U') IS NOT NULL DBCC CHECKIDENT ('order_items', RESEED, 0);
IF OBJECT_ID('loyalty_transactions', 'U') IS NOT NULL DBCC CHECKIDENT ('loyalty_transactions', RESEED, 0);
IF OBJECT_ID('customer_reviews', 'U') IS NOT NULL DBCC CHECKIDENT ('customer_reviews', RESEED, 0);
IF OBJECT_ID('ingredients', 'U') IS NOT NULL DBCC CHECKIDENT ('ingredients', RESEED, 0);
IF OBJECT_ID('shifts', 'U') IS NOT NULL DBCC CHECKIDENT ('shifts', RESEED, 0);
IF OBJECT_ID('payment_logs', 'U') IS NOT NULL DBCC CHECKIDENT ('payment_logs', RESEED, 0);
IF OBJECT_ID('password_resets', 'U') IS NOT NULL DBCC CHECKIDENT ('password_resets', RESEED, 0);
IF OBJECT_ID('inventory_audits', 'U') IS NOT NULL DBCC CHECKIDENT ('inventory_audits', RESEED, 0);
IF OBJECT_ID('audit_logs', 'U') IS NOT NULL DBCC CHECKIDENT ('audit_logs', RESEED, 0);
GO

-- =========================================================================
-- STEP 4: CHÈN DỮ LIỆU ĐẦY ĐỦ VÀO TOÀN BỘ HỆ THỐNG
-- =========================================================================

-- 1. Roles (Đã được tạo bởi DatabaseInitializer của BE - Không chèn lại)

-- 2. Users bổ sung (Chỉ chèn các tài khoản không có sẵn trong hệ thống)
INSERT INTO users (full_name, email, phone, password_hash, roleid, status, created_at, updated_at) VALUES
(N'Trần Thị Mỹ Duyên (QL2)', 'manager2@coffee.com', '0945678901', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', (SELECT roleid FROM roles WHERE role_name='MANAGER'), 'Active', GETDATE(), GETDATE()),
(N'Hoàng Văn Nam (Thu Ngân 2)', 'cashier2@coffee.com', '0967890123', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', (SELECT roleid FROM roles WHERE role_name='CASHIER'), 'Active', GETDATE(), GETDATE()),
(N'Trần Thanh Hà', 'thanhha@gmail.com', '0918889999', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', (SELECT roleid FROM roles WHERE role_name='CUSTOMER'), 'Active', GETDATE(), GETDATE()),
(N'Nguyễn Minh Tuấn', 'minhtuan@gmail.com', '0903334444', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', (SELECT roleid FROM roles WHERE role_name='CUSTOMER'), 'Active', GETDATE(), GETDATE());

-- 3. Customers (Thông tin khách hàng thành viên & Tích điểm)
INSERT INTO customers (userid, loyalty_points, membership_tier)
SELECT userid, 450, 'Silver' FROM users WHERE email='customer@coffee.com' UNION ALL
SELECT userid, 120, 'Bronze' FROM users WHERE email='thanhha@gmail.com' UNION ALL
SELECT userid, 850, 'Gold' FROM users WHERE email='minhtuan@gmail.com';

-- 4. Branches (Danh sách Chi nhánh hệ thống)
INSERT INTO branches (branch_name, address, latitude, longitude, opening_time, closing_time, status, created_at) VALUES
(N'CaffeShop Hai Bà Trưng', N'120 Hai Bà Trưng, Phường Đa Kao, Quận 1, TP. HCM', 10.782500, 106.697000, '07:00:00', '22:30:00', 'Open', GETDATE()),
(N'CaffeShop Nguyễn Đình Chiểu', N'25 Nguyễn Đình Chiểu, Phường Đa Kao, Quận 1, TP. HCM', 10.786500, 106.699500, '07:00:00', '22:00:00', 'Open', GETDATE()),
(N'CaffeShop Lê Quý Đôn', N'15 Lê Quý Đôn, Phường Võ Thị Sáu, Quận 3, TP. HCM', 10.778800, 106.692500, '07:00:00', '23:00:00', 'Open', GETDATE()),
(N'CaffeShop Phan Xích Long', N'198 Phan Xích Long, Phường 2, Quận Phú Nhuận, TP. HCM', 10.798500, 106.689000, '07:00:00', '22:30:00', 'Open', GETDATE());

-- 5. UserBranches (Phân công Nhân viên về các Chi nhánh)
INSERT INTO user_branches (UserID, BranchID, assigned_at)
SELECT userid, 1, GETDATE() FROM users WHERE email='manager@coffee.com' UNION ALL
SELECT userid, 1, GETDATE() FROM users WHERE email='cashier@coffee.com' UNION ALL
SELECT userid, 1, GETDATE() FROM users WHERE email='barista@coffee.com' UNION ALL
SELECT userid, 1, GETDATE() FROM users WHERE email='waiter@coffee.com' UNION ALL
SELECT userid, 2, GETDATE() FROM users WHERE email='manager2@coffee.com' UNION ALL
SELECT userid, 2, GETDATE() FROM users WHERE email='cashier2@coffee.com';

-- 6. Categories (Danh mục Menu)
INSERT INTO categories (category_name, status, description, image_url) VALUES
(N'Cà Phê', 'Active', N'Cà phê truyền thống Việt Nam và Ý', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300'),
(N'Trà Trái Cây', 'Active', N'Trà tươi mát kết hợp với các loại quả', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300'),
(N'Đá Xay', 'Active', N'Đồ uống đá xay mát lạnh, ngọt ngào', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300'),
(N'Bánh Ngọt', 'Active', N'Bánh ngọt ăn kèm tuyệt hảo', 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?q=80&w=300');

-- 7. MenuItems (Sản phẩm trong Menu)
INSERT INTO menu_items (categoryid, sku, item_name, base_price, tax_rate, is_available, description, image_url, created_at) VALUES
(1, 'CF-DEN', N'Cà Phê Đen Đá', 29000.00, 10.00, 1, N'Cà phê đen nguyên chất pha phin đậm đà', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300', GETDATE()),
(1, 'CF-SUA', N'Cà Phê Sữa Đá', 35000.00, 10.00, 1, N'Cà phê phin kết hợp với sữa đặc béo ngậy', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300', GETDATE()),
(1, 'CF-BAC', N'Bạc Xỉu', 35000.00, 10.00, 1, N'Nhiều sữa ít cà phê ngọt dịu dễ uống', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300', GETDATE()),
(2, 'TR-DAO', N'Trà Đào Cam Sả', 45000.00, 10.00, 1, N'Trà đào tươi mát kết hợp hương vị cam sả', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300', GETDATE()),
(2, 'TR-VAI', N'Trà Vải Lài', 45000.00, 10.00, 1, N'Trà lài dịu nhẹ kết hợp với quả vải ngâm ngọt lịm', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300', GETDATE()),
(3, 'DX-MAT', N'Matcha Đá Xay', 55000.00, 10.00, 1, N'Bột matcha Uji thượng hạng kết hợp kem tươi', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300', GETDATE()),
(3, 'DX-SOC', N'Sô-cô-la Đá Xay', 55000.00, 10.00, 1, N'Sô-cô-la Bỉ nguyên chất đá xay béo ngậy', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300', GETDATE()),
(4, 'BA-TIR', N'Tiramisu', 49000.00, 10.00, 1, N'Bánh ngọt truyền thống hương vị cà phê và cacao', 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?q=80&w=300', GETDATE());

-- 8. BranchMenuItems (Phân phối Menu về từng Chi nhánh)
INSERT INTO branch_menu_items (BranchID, menu_itemid, is_available)
SELECT b.branchid, m.menu_itemid, 1
FROM branches b CROSS JOIN menu_items m;

-- 9. CustomizationGroups (Nhóm tùy chỉnh)
INSERT INTO customization_groups (group_name, min_select, max_select) VALUES
(N'Kích cỡ', 1, 1),
(N'Mức đường', 1, 1),
(N'Mức đá', 1, 1),
(N'Topping thêm', 0, 3);

-- 10. CustomizationOptions (Chi tiết lựa chọn tùy chỉnh)
INSERT INTO customization_options (groupid, option_name, extra_price, is_available) VALUES
(1, N'Size S', 0.00, 1),
(1, N'Size M', 5000.00, 1),
(1, N'Size L', 10000.00, 1),
(2, N'100% Đường', 0.00, 1),
(2, N'70% Đường', 0.00, 1),
(2, N'50% Đường', 0.00, 1),
(2, N'0% Đường', 0.00, 1),
(3, N'100% Đá', 0.00, 1),
(3, N'70% Đá', 0.00, 1),
(3, N'50% Đá', 0.00, 1),
(3, N'0% Đá', 0.00, 1),
(4, N'Trân châu hoàng kim', 10000.00, 1),
(4, N'Thạch đào', 8000.00, 1),
(4, N'Kem phô mai', 12000.00, 1);

-- 11. MenuItemCustomizations (Gán nhóm tùy chọn cho sản phẩm)
INSERT INTO menu_item_customizations (GroupID, menu_itemid)
SELECT 1, menu_itemid FROM menu_items WHERE sku <> 'BA-TIR';

INSERT INTO menu_item_customizations (GroupID, menu_itemid)
SELECT 2, menu_itemid FROM menu_items WHERE sku <> 'BA-TIR';

INSERT INTO menu_item_customizations (GroupID, menu_itemid)
SELECT 3, menu_itemid FROM menu_items WHERE sku <> 'BA-TIR';

INSERT INTO menu_item_customizations (GroupID, menu_itemid)
SELECT 4, menu_itemid FROM menu_items WHERE categoryid IN (1, 2, 3);

-- 12. Coupons (Mã khuyến mãi)
INSERT INTO coupons (code, discount_type, discount_value, min_order_value, max_discount_amount, start_date, end_date, usage_limit, used_count, is_active) VALUES
('COFFEE10', 'Percentage', 10.00, 50000.00, 20000.00, '2026-01-01T00:00:00Z', '2026-12-31T23:59:59Z', 1000, 2, 1),
('CHAOBAN', 'FixedAmount', 20000.00, 60000.00, 20000.00, '2026-01-01T00:00:00Z', '2026-12-31T23:59:59Z', 500, 1, 1),
('SUMMER15', 'Percentage', 15.00, 80000.00, 30000.00, '2026-06-01T00:00:00Z', '2026-08-31T23:59:59Z', 300, 0, 1);

-- 13. Ingredients (Quản lý Kho Nguyên liệu)
INSERT INTO ingredients (ingredient_name, unit_type, created_at) VALUES
(N'Hạt Cà Phê Robusta', N'Kg', GETDATE()),
(N'Sữa Đặc Ngôi Sao Phương Nam', N'Hộp', GETDATE()),
(N'Sữa Tươi Thanh Trùng', N'Lít', GETDATE()),
(N'Trà Đào Túi Lọc', N'Gói', GETDATE()),
(N'Syrup Đào Monin', N'Chai', GETDATE()),
(N'Bột Matcha Uji', N'Kg', GETDATE()),
(N'Trân Châu Hoàng Kim', N'Kg', GETDATE());

-- 14. Recipes (Công thức chế biến từng món)
INSERT INTO recipes (menu_itemid, IngredientID, standard_quantity) VALUES
(1, 1, 0.020), -- Cà phê đen: 20g hạt cà phê
(2, 1, 0.020), -- Cà phê sữa: 20g hạt cà phê
(2, 2, 0.050), -- Cà phê sữa: 0.05 hộp sữa đặc
(3, 1, 0.010), -- Bạc xỉu: 10g hạt cà phê
(3, 2, 0.080), -- Bạc xỉu: 0.08 hộp sữa đặc
(3, 3, 0.050), -- Bạc xỉu: 0.05L sữa tươi
(4, 4, 1.000), -- Trà đào: 1 túi lọc
(4, 5, 0.030), -- Trà đào: 0.03 chai syrup
(6, 6, 0.015), -- Matcha đá xay: 15g bột matcha
(6, 3, 0.100); -- Matcha đá xay: 0.1L sữa tươi

-- 15. BranchInventory (Tồn kho thực tế tại các chi nhánh)
INSERT INTO branch_inventory (BranchID, IngredientID, current_stock, safe_threshold, updated_at) VALUES
(1, 1, 25.500, 5.000, GETDATE()), -- Chi nhánh 1: 25.5kg cà phê
(1, 2, 40.000, 10.000, GETDATE()), -- Chi nhánh 1: 40 hộp sữa đặc
(1, 3, 18.000, 5.000, GETDATE()), -- Chi nhánh 1: 18L sữa tươi
(1, 4, 100.000, 20.000, GETDATE()),
(1, 5, 12.000, 3.000, GETDATE()),
(1, 6, 8.000, 2.000, GETDATE()),
(1, 7, 15.000, 3.000, GETDATE()),
(2, 1, 18.000, 5.000, GETDATE()), -- Chi nhánh 2
(2, 2, 25.000, 10.000, GETDATE()),
(2, 3, 12.000, 5.000, GETDATE());

-- 16. Shifts (Quản lý Ca làm việc của Thu ngân)
INSERT INTO shifts (branchid, cashierid, start_time, end_time, opening_balance, closing_balance, actual_balance, status) VALUES
(1, (SELECT userid FROM users WHERE email='cashier@coffee.com'), DATEADD(hour, -8, GETDATE()), DATEADD(hour, -1, GETDATE()), 500000.00, 3250000.00, 3250000.00, N'CLOSED'),
(1, (SELECT userid FROM users WHERE email='cashier@coffee.com'), DATEADD(hour, -1, GETDATE()), NULL, 500000.00, NULL, NULL, N'OPEN');

-- 17. Orders (Đơn đặt hàng)
INSERT INTO orders (order_code, customerid, branchid, shiftid, cashierid, order_source, fulfillment_mode, order_status, payment_method, payment_status, total_amount, discount_amount, vatamount, final_amount, created_at, updated_at) VALUES
('ORD-20260723-001', 
 (SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='customer@coffee.com'), 
 1, 1, 
 (SELECT userid FROM users WHERE email='cashier@coffee.com'), 
 'MOBILE_APP', 'DINE_IN', 'COMPLETED', 'PAYOS', 'PAID', 80000.00, 10000.00, 7000.00, 77000.00, DATEADD(hour, -5, GETDATE()), DATEADD(hour, -5, GETDATE())),

('ORD-20260723-002', 
 (SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='thanhha@gmail.com'), 
 1, 1, 
 (SELECT userid FROM users WHERE email='cashier@coffee.com'), 
 'POS_IN_STORE', 'TAKE_AWAY', 'COMPLETED', 'CASH', 'PAID', 110000.00, 20000.00, 9000.00, 99000.00, DATEADD(hour, -3, GETDATE()), DATEADD(hour, -3, GETDATE())),

('ORD-20260723-003', 
 (SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='minhtuan@gmail.com'), 
 1, 1, 
 (SELECT userid FROM users WHERE email='cashier@coffee.com'), 
 'MOBILE_APP', 'DELIVERY', 'COMPLETED', 'MOMO', 'PAID', 104000.00, 0.00, 10400.00, 114400.00, DATEADD(hour, -2, GETDATE()), DATEADD(hour, -2, GETDATE())),

('ORD-20260723-004', 
 NULL, 
 1, 2, 
 (SELECT userid FROM users WHERE email='cashier@coffee.com'), 
 'POS_IN_STORE', 'DINE_IN', 'PENDING', 'CASH', 'UNPAID', 35000.00, 0.00, 3500.00, 38500.00, GETDATE(), GETDATE());

-- 18. OrderItems (Chi tiết món ăn trong từng Đơn hàng)
INSERT INTO order_items (orderid, quantity, unit_price, sub_total, notes) VALUES
(1, 1, 35000.00, 40000.00, N'Ít ngọt'), -- Cà phê sữa Size M (+5k)
(1, 1, 45000.00, 45000.00, N'Nhiều sả'), -- Trà đào
(2, 2, 55000.00, 110000.00, N'Cho thêm ống hút lớn'), -- Matcha đá xay
(3, 1, 55000.00, 55000.00, N'Thêm kem phô mai'), -- Sô-cô-la đá xay
(3, 1, 49000.00, 49000.00, N'Ăn ngay'), -- Bánh Tiramisu
(4, 1, 35000.00, 35000.00, N'Nhiều đá'); -- Bạc xỉu

-- 19. OrderItemCustomizations (Tùy chọn đã chọn của từng món)
INSERT INTO order_item_customizations (order_itemid, optionid, option_price) VALUES
(1, 2, 5000.00), -- Size M (+5k)
(1, 6, 0.00),    -- 50% Đường
(1, 8, 0.00),    -- 100% Đá
(4, 14, 12000.00); -- Kem phô mai (+12k)

-- 20. PaymentLogs (Lịch sử cổng thanh toán PayOS / Momo)
INSERT INTO payment_logs (orderid, gateway_name, transaction_reference, amount, response_code, payload, created_at) VALUES
(1, 'PAYOS', 'POS-PAYOS-99882211', 77000.00, '00', N'{"code":"00","desc":"Success","orderCode":172172001}', DATEADD(hour, -5, GETDATE())),
(3, 'MOMO', 'MOMO-20260723-887711', 114400.00, '0', N'{"resultCode":0,"message":"Success"}', DATEADD(hour, -2, GETDATE()));

-- 21. LoyaltyTransactions (Lịch sử Tích / Tiêu điểm thành viên)
INSERT INTO loyalty_transactions (customerid, orderid, transaction_type, points_earned, points_redeemed, created_at) VALUES
((SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='customer@coffee.com'), 1, 'EARN', 35, 0, DATEADD(hour, -5, GETDATE())),
((SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='thanhha@gmail.com'), 2, 'EARN', 45, 0, DATEADD(hour, -3, GETDATE())),
((SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='minhtuan@gmail.com'), 3, 'EARN', 55, 0, DATEADD(hour, -2, GETDATE()));

-- 22. CustomerReviews (Đánh giá của Khách hàng)
INSERT INTO customer_reviews (customerid, orderid, rating, comments, created_at) VALUES
((SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='customer@coffee.com'), 1, 5, N'Cà phê béo ngậy, giao nhanh và đóng gói rất cẩn thận!', DATEADD(hour, -4, GETDATE())),
((SELECT customerid FROM customers c JOIN users u ON c.userid=u.userid WHERE u.email='minhtuan@gmail.com'), 3, 5, N'Bánh Tiramisu rất tươi ngon, matcha thơm đậm đà.', DATEADD(hour, -1, GETDATE()));

-- 23. InventoryAudits (Phiếu kiểm kê kho)
INSERT INTO inventory_audits (branchid, managerid, audit_date, status, total_variance_value, created_at) VALUES
(1, (SELECT userid FROM users WHERE email='manager@coffee.com'), GETDATE(), N'COMPLETED', -35000.00, GETDATE());

-- 24. InventoryAuditDetails (Chi tiết chênh lệch kiểm kê)
INSERT INTO inventory_audit_details (AuditID, IngredientID, system_stock, actual_stock, variance, reason_code, notes) VALUES
(1, 1, 26.000, 25.500, -0.500, N'SPOILAGE', N'Hao hụt khi rang xay cà phê'),
(1, 2, 40.000, 40.000, 0.000, N'NORMAL', N'Khớp hoàn toàn');

-- 25. PasswordResets (Lịch sử OTP Quên mật khẩu)
INSERT INTO password_resets (userid, otpcode, expires_at, is_used, created_at) VALUES
((SELECT userid FROM users WHERE email='customer@coffee.com'), '654321', DATEADD(minute, 15, GETDATE()), 0, GETDATE());

-- 26. AuditLogs (Nhật ký hệ thống)
INSERT INTO audit_logs (recordid, changed_by_userid, Action, table_name, old_data, new_data, changed_at) VALUES
(1, 1, 'UPDATE', 'branches', N'{"status":"Closed"}', N'{"status":"Open"}', GETDATE());
GO

-- -------------------------------------------------------------------------
-- STEP 5: Bật lại tất cả khóa ngoại sau khi đã chèn xong dữ liệu
-- -------------------------------------------------------------------------
EXEC sp_MSforeachtable "ALTER TABLE ? CHECK CONSTRAINT all";
GO

PRINT N'=========================================================================';
PRINT N'===> ĐÃ RESET VÀ CHÈN THÀNH CÔNG DỮ LIỆU SEED (KHÔNG TRÙNG LẶP ROLE/USER HỆ THỐNG)!';
PRINT N'=========================================================================';
