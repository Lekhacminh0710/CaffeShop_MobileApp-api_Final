-- =========================================================================
-- DATABASE RESET & INITIAL SEED DATA FOR SQL SERVER
-- (Khớp với schema PascalCase thực tế: Branches, MenuItems, Categories, ...)
-- =========================================================================

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;

-- 1. Tạm thời vô hiệu hóa tất cả khóa ngoại để tránh lỗi ràng buộc khi xóa
EXEC sp_MSforeachtable "ALTER TABLE ? NOCHECK CONSTRAINT all"

-- 2. Xóa dữ liệu cũ của toàn bộ các bảng liên quan
DELETE FROM LoyaltyTransactions;
DELETE FROM OrderItemCustomizations;
DELETE FROM OrderItems;
DELETE FROM Orders;
DELETE FROM BranchMenuItems;
DELETE FROM MenuItemCustomizations;
DELETE FROM CustomizationOptions;
DELETE FROM CustomizationGroups;
DELETE FROM MenuItems;
DELETE FROM Categories;
DELETE FROM Branches;
DELETE FROM Customers;
DELETE FROM Users;
DELETE FROM Roles;
DELETE FROM Coupons;

-- 3. Reset các cột ID tự tăng (IDENTITY) về 0 để dữ liệu chèn mới bắt đầu từ 1
DBCC CHECKIDENT ('Roles', RESEED, 0);
DBCC CHECKIDENT ('Users', RESEED, 0);
DBCC CHECKIDENT ('Customers', RESEED, 0);
DBCC CHECKIDENT ('Branches', RESEED, 0);
DBCC CHECKIDENT ('Categories', RESEED, 0);
DBCC CHECKIDENT ('MenuItems', RESEED, 0);
DBCC CHECKIDENT ('CustomizationGroups', RESEED, 0);
DBCC CHECKIDENT ('CustomizationOptions', RESEED, 0);
DBCC CHECKIDENT ('Coupons', RESEED, 0);

-- 4. Bật lại tất cả khóa ngoại sau khi đã xóa và reset sạch sẽ
EXEC sp_MSforeachtable "ALTER TABLE ? CHECK CONSTRAINT all"

-- =========================================================================
-- CHÈN DỮ LIỆU SEED MẪU
-- =========================================================================

-- 1. Insert Roles
-- Lưu ý: WAITER phải chèn SAU CUNG để không làm lệch RoleID 1-5 hiện có
-- (một số chỗ trong code, vd RegisterService/UserServiceImpl, mặc định RoleID=5=CUSTOMER).
INSERT INTO Roles (RoleName, Description) VALUES
('ADMIN', 'System Administrator'),
('MANAGER', 'Store Manager'),
('CASHIER', 'Front Counter Cashier'),
('BARISTA', 'Drink Bar Barista'),
('CUSTOMER', 'Mobile App Customer'),
('WAITER', 'Table Service Waiter/Waitress');

-- 2. Insert Users (Mật khẩu mặc định: "123456" đã được Bcrypt băm)
INSERT INTO Users (FullName, Email, Phone, PasswordHash, RoleID, Status, CreatedAt, UpdatedAt) VALUES
(N'Vũ Quốc Admin', 'admin@coffee.com', '0977777777', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 1, 'Active', GETDATE(), GETDATE()),
(N'Lê Hoàng Quản Lý', 'manager@coffee.com', '0934567890', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 2, 'Active', GETDATE(), GETDATE()),
(N'Trần Thị Thu Ngân', 'cashier@coffee.com', '0987654321', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 3, 'Active', GETDATE(), GETDATE()),
(N'Phạm Văn Pha Chế', 'barista@coffee.com', '0901234567', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 4, 'Active', GETDATE(), GETDATE()),
(N'Nguyễn Văn Khách', 'customer@coffee.com', '0912345678', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 5, 'Active', GETDATE(), GETDATE()),
(N'Đỗ Thị Phục Vụ', 'waiter@coffee.com', '0909998888', '$2b$10$EN5yZAxbBRqylesDNpsBV.r1kna7MlpdSpLBIX8q7Hv4xnGeBLX7.', 6, 'Active', GETDATE(), GETDATE());

-- 3. Insert Customers (Liên kết tài khoản khách hàng)
INSERT INTO Customers (UserID, LoyaltyPoints, MembershipTier) VALUES
(5, 320, 'Bronze');

-- 4. Insert Branches (Chi nhánh)
INSERT INTO Branches (BranchName, Address, Latitude, Longitude, OpeningTime, ClosingTime, Status) VALUES
(N'CaffeShop Hai Bà Trưng', N'120 Hai Bà Trưng, Phường Đa Kao, Quận 1, TP. HCM', 10.782500, 106.697000, '07:00', '22:30', 'Open'),
(N'CaffeShop Nguyễn Đình Chiểu', N'25 Nguyễn Đình Chiểu, Phường Đa Kao, Quận 1, TP. HCM', 10.786500, 106.699500, '07:00', '22:00', 'Open'),
(N'CaffeShop Lê Quý Đôn', N'15 Lê Quý Đôn, Phường Võ Thị Sáu, Quận 3, TP. HCM', 10.778800, 106.692500, '07:00', '23:00', 'Open'),
(N'CaffeShop Phan Xích Long', N'198 Phan Xích Long, Phường 2, Quận Phú Nhuận, TP. HCM', 10.798500, 106.689000, '07:00', '22:30', 'Open');

-- 5. Insert Categories (Danh mục)
INSERT INTO Categories (CategoryName, Status, Description, ImageUrl) VALUES
(N'Cà Phê', 'Active', N'Cà phê truyền thống Việt Nam và Ý', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300'),
(N'Trà Trái Cây', 'Active', N'Trà tươi mát kết hợp với các loại quả', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300'),
(N'Đá Xay', 'Active', N'Đồ uống đá xay mát lạnh, ngọt ngào', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300'),
(N'Bánh Ngọt', 'Active', N'Bánh ngọt ăn kèm tuyệt hảo', 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?q=80&w=300');

-- 6. Insert MenuItems (Sản phẩm)
INSERT INTO MenuItems (CategoryID, SKU, ItemName, BasePrice, TaxRate, IsAvailable, Description, ImageUrl) VALUES
(1, 'CF-DEN', N'Cà Phê Đen Đá', 29000.00, 10.00, 1, N'Cà phê đen nguyên chất pha phin đậm đà', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300'),
(1, 'CF-SUA', N'Cà Phê Sữa Đá', 35000.00, 10.00, 1, N'Cà phê phin kết hợp với sữa đặc béo ngậy', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300'),
(1, 'CF-BAC', N'Bạc Xỉu', 35000.00, 10.00, 1, N'Nhiều sữa ít cà phê ngọt dịu dễ uống', 'https://images.unsplash.com/photo-1541167760496-1628856ab772?q=80&w=300'),
(2, 'TR-DAO', N'Trà Đào Cam Sả', 45000.00, 10.00, 1, N'Trà đào tươi mát kết hợp hương vị cam sả', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300'),
(2, 'TR-VAI', N'Trà Vải Lài', 45000.00, 10.00, 1, N'Trà lài dịu nhẹ kết hợp với quả vải ngâm ngọt lịm', 'https://images.unsplash.com/photo-1498804103079-a6351b050096?q=80&w=300'),
(3, 'DX-MAT', N'Matcha Đá Xay', 55000.00, 10.00, 1, N'Bột matcha Uji thượng hạng kết hợp kem tươi', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300'),
(3, 'DX-SOC', N'Sô-cô-la Đá Xay', 55000.00, 10.00, 1, N'Sô-cô-la Bỉ nguyên chất đá xay béo ngậy', 'https://images.unsplash.com/photo-1572490122747-3968b75cc699?q=80&w=300'),
(4, 'BA-TIR', N'Tiramisu', 49000.00, 10.00, 1, N'Bánh ngọt truyền thống hương vị cà phê và cacao', 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?q=80&w=300');

-- 7. Insert BranchMenuItems (Phân phối toàn bộ món về toàn bộ chi nhánh)
INSERT INTO BranchMenuItems (BranchID, MenuItemID, IsAvailable)
SELECT b.BranchID, m.MenuItemID, 1
FROM Branches b CROSS JOIN MenuItems m;

-- 8. Insert CustomizationGroups (Nhóm tùy chỉnh)
INSERT INTO CustomizationGroups (GroupName, MinSelect, MaxSelect) VALUES
(N'Kích cỡ', 1, 1),
(N'Mức đường', 1, 1),
(N'Mức đá', 1, 1),
(N'Topping thêm', 0, 3);

-- 9. Insert CustomizationOptions (Tùy chọn chi tiết)
INSERT INTO CustomizationOptions (GroupID, OptionName, ExtraPrice, IsAvailable) VALUES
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

-- 10. Gán tùy chọn cho các món (Trừ Tiramisu không gán kích cỡ/đường/đá)
INSERT INTO MenuItemCustomizations (GroupID, MenuItemID)
SELECT 1, MenuItemID FROM MenuItems WHERE SKU <> 'BA-TIR';

INSERT INTO MenuItemCustomizations (GroupID, MenuItemID)
SELECT 2, MenuItemID FROM MenuItems WHERE SKU <> 'BA-TIR';

INSERT INTO MenuItemCustomizations (GroupID, MenuItemID)
SELECT 3, MenuItemID FROM MenuItems WHERE SKU <> 'BA-TIR';

INSERT INTO MenuItemCustomizations (GroupID, MenuItemID)
SELECT 4, MenuItemID FROM MenuItems WHERE CategoryID IN (1, 2, 3);

-- 11. Insert Coupons (Mã giảm giá)
INSERT INTO Coupons (Code, DiscountType, DiscountValue, MinOrderValue, MaxDiscountAmount, StartDate, EndDate, UsageLimit, UsedCount, IsActive) VALUES
('COFFEE10', 'Percentage', 10.00, 50000.00, 20000.00, '2026-01-01T00:00:00Z', '2026-12-31T23:59:59Z', 1000, 0, 1),
('CHAOBAN', 'FixedAmount', 20000.00, 60000.00, 20000.00, '2026-01-01T00:00:00Z', '2026-12-31T23:59:59Z', 500, 0, 1);
