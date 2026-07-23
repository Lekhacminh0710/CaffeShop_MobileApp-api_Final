package com.example.ceffeshop_mobileappdev.config;

import com.example.ceffeshop_mobileappdev.entity.Role;
import com.example.ceffeshop_mobileappdev.entity.User;
import com.example.ceffeshop_mobileappdev.repository.RoleRepository;
import com.example.ceffeshop_mobileappdev.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DatabaseInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        log.info("=== KIỂM TRA & TỰ ĐỘNG KHỞI TẠO DỮ LIỆU TÀI KHOẢN HỆ THỐNG ===");
        try {
            // 1. Đảm bảo đủ các Roles
            Map<String, Role> roleMap = ensureRoles();

            // 2. Đảm bảo các tài khoản mặc định tồn tại & chuẩn mật khẩu "123456"
            ensureUser("admin@coffee.com", "Vũ Quốc Admin", "0977777777", roleMap.get("ADMIN"));
            ensureUser("manager@coffee.com", "Lê Hoàng Quản Lý", "0934567890", roleMap.get("MANAGER"));
            ensureUser("cashier@coffee.com", "Trần Thị Thu Ngân", "0987654321", roleMap.get("CASHIER"));
            ensureUser("barista@coffee.com", "Phạm Văn Pha Chế", "0901234567", roleMap.get("BARISTA"));
            ensureUser("customer@coffee.com", "Nguyễn Văn Khách", "0912345678", roleMap.get("CUSTOMER"));
            ensureUser("waiter@coffee.com", "Đỗ Thị Phục Vụ", "0909998888", roleMap.get("WAITER"));

            log.info("=== KHỞI TẠO TÀI KHOẢN HỆ THỐNG HOÀN TẤT - TẤT CẢ MẬT KHẨU LÀ '123456' ===");
        } catch (Exception e) {
            log.error("Lỗi khi khởi tạo tài khoản hệ thống: {}", e.getMessage(), e);
        }
    }

    private Map<String, Role> ensureRoles() {
        Map<String, String> defaultRoles = new HashMap<>();
        defaultRoles.put("ADMIN", "System Administrator");
        defaultRoles.put("MANAGER", "Store Manager");
        defaultRoles.put("CASHIER", "Front Counter Cashier");
        defaultRoles.put("BARISTA", "Drink Bar Barista");
        defaultRoles.put("CUSTOMER", "Mobile App Customer");
        defaultRoles.put("WAITER", "Table Service Waiter/Waitress");

        Map<String, Role> resultMap = new HashMap<>();

        for (Map.Entry<String, String> entry : defaultRoles.entrySet()) {
            String roleName = entry.getKey();
            String description = entry.getValue();

            Role role = roleRepository.findByRoleName(roleName)
                    .orElseGet(() -> {
                        log.info("Tạo mới Role: {}", roleName);
                        Role r = new Role();
                        r.setRoleName(roleName);
                        r.setDescription(description);
                        return roleRepository.save(r);
                    });
            resultMap.put(roleName, role);
        }

        return resultMap;
    }

    private void ensureUser(String email, String fullName, String phone, Role role) {
        String defaultPassword = "123456";

        User user = userRepository.findOneByEmailIgnoreCase(email).orElse(null);

        if (user == null) {
            log.info("Tạo mới tài khoản hệ thống: {} ({})", email, role.getRoleName());
            user = new User();
            user.setEmail(email);
            user.setFullName(fullName);
            user.setPhone(phone);
            user.setPasswordHash(passwordEncoder.encode(defaultPassword));
            user.setRoleID(role);
            user.setStatus("Active");
            user.setCreatedAt(Instant.now());
            user.setUpdatedAt(Instant.now());
            userRepository.save(user);
        } else {
            // Kiểm tra mật khẩu xem có tương thích với "123456" không
            boolean isPasswordCorrect = false;
            try {
                isPasswordCorrect = passwordEncoder.matches(defaultPassword, user.getPasswordHash());
            } catch (Exception ignored) {}

            if (!isPasswordCorrect) {
                log.info("Cập nhật lại hash mật khẩu '123456' cho tài khoản: {}", email);
                user.setPasswordHash(passwordEncoder.encode(defaultPassword));
                user.setStatus("Active");
                user.setUpdatedAt(Instant.now());
                userRepository.save(user);
            }
        }
    }
}
