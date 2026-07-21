package com.example.ceffeshop_mobileappdev.service;

import com.example.ceffeshop_mobileappdev.entity.Customer;
import com.example.ceffeshop_mobileappdev.entity.Role;
import com.example.ceffeshop_mobileappdev.entity.User;
import com.example.ceffeshop_mobileappdev.repository.CustomerRepository;
import com.example.ceffeshop_mobileappdev.repository.RoleRepository;
import com.example.ceffeshop_mobileappdev.repository.UserRepository;
import com.example.ceffeshop_mobileappdev.service.dto.UserDTO;
import com.example.ceffeshop_mobileappdev.service.dto.request.RegisterRequest;
import com.example.ceffeshop_mobileappdev.service.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * UC-AUTH-02 Register (mục 3.2.2 SRS) — tự đăng ký tài khoản Customer công khai.
 * Khác với {@link UserService#createUser}: luôn gán Role=CUSTOMER (không cho client chọn role),
 * và khởi tạo thêm bản ghi {@link Customer} (LoyaltyPoints=0, MembershipTier=Bronze theo Entity Detail).
 */
@Service
@RequiredArgsConstructor
public class RegisterService {

    private static final String CUSTOMER_ROLE_NAME = "CUSTOMER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuditLogService auditLogService;

    @Transactional
    public UserDTO register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp");
        }
        if (!request.isAgreeTerms()) {
            throw new IllegalArgumentException("Bạn cần đồng ý với Điều khoản sử dụng");
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new IllegalArgumentException("Số điện thoại này đã được sử dụng");
        }
        boolean hasEmail = request.getEmail() != null && !request.getEmail().isBlank();
        if (hasEmail && userRepository.existsByEmail(request.getEmail())) {
            // MSG05
            throw new IllegalArgumentException("This email address is already in use. Please use a different one.");
        }

        Role customerRole = roleRepository.findByRoleName(CUSTOMER_ROLE_NAME)
                .orElseThrow(() -> new IllegalStateException("Chưa cấu hình Role CUSTOMER trong hệ thống"));

        User user = new User();
        user.setFullName(request.getFullName().trim());
        // Email là NOT NULL ở tầng DB (Entity Detail) — nếu khách không nhập, tự sinh placeholder
        // duy nhất theo số điện thoại để không vi phạm ràng buộc, không dùng để đăng nhập/liên hệ.
        user.setEmail(hasEmail ? request.getEmail().trim() : request.getPhone() + "@no-email.caffeshop.local");
        user.setPhone(request.getPhone().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRoleID(customerRole);
        user.setStatus("Active");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        User savedUser = userRepository.save(user);

        Customer customer = new Customer();
        customer.setUserID(savedUser);
        customer.setLoyaltyPoints(0);
        customer.setMembershipTier("Bronze");
        customerRepository.save(customer);

        UserDTO created = userMapper.toDto(savedUser);
        auditLogService.log("Users", "INSERT", savedUser.getId(), null, created);
        return created;
    }
}
