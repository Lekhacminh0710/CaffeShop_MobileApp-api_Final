package com.example.ceffeshop_mobileappdev.service;

import com.example.ceffeshop_mobileappdev.entity.PasswordReset;
import com.example.ceffeshop_mobileappdev.entity.User;
import com.example.ceffeshop_mobileappdev.repository.PasswordResetRepository;
import com.example.ceffeshop_mobileappdev.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * UC-AUTH-03 Forgot Password (mục 3.2.3 SRS).
 * BR-01: phản hồi generic dù tài khoản không tồn tại (chống dò tài khoản).
 * BR-02: cooldown 60s giữa 2 lần gửi OTP cho cùng tài khoản.
 * BR-03: OTP hết hạn sau 10 phút. BR-04: OTP dùng 1 lần duy nhất.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Logger LOG = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int OTP_TTL_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    private final UserRepository userRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public void initReset(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return;
        }
        Optional<User> userOpt = findByIdentifier(identifier.trim());
        if (userOpt.isEmpty()) {
            // BR-01: không tiết lộ tài khoản có tồn tại hay không, im lặng thoát.
            LOG.debug("Forgot-password request cho tài khoản không tồn tại: {}", identifier);
            return;
        }
        User user = userOpt.get();

        List<PasswordReset> recent = passwordResetRepository.findAll().stream()
                .filter(r -> r.getUserID() != null && r.getUserID().getId().equals(user.getId()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .toList();
        if (!recent.isEmpty()) {
            Instant lastCreatedAt = recent.get(0).getCreatedAt();
            if (lastCreatedAt != null && lastCreatedAt.plusSeconds(RESEND_COOLDOWN_SECONDS).isAfter(Instant.now())) {
                throw new IllegalStateException("Too many requests. Please wait before trying again.");
            }
        }

        String otp = generateOtp();
        PasswordReset reset = new PasswordReset();
        reset.setUserID(user);
        reset.setOTPCode(otp);
        reset.setExpiresAt(Instant.now().plus(OTP_TTL_MINUTES, ChronoUnit.MINUTES));
        reset.setIsUsed(false);
        reset.setCreatedAt(Instant.now());
        passwordResetRepository.save(reset);

        mailService.sendOtpEmail(user.getEmail(), user.getFullName(), otp);
    }

    @Transactional
    public void finishReset(String identifier, String otpCode, String newPassword) {
        if (identifier == null || identifier.isBlank() || otpCode == null || otpCode.isBlank()) {
            throw new IllegalArgumentException("Thiếu thông tin xác thực OTP");
        }
        User user = findByIdentifier(identifier.trim())
                .orElseThrow(() -> new IllegalArgumentException("OTP không hợp lệ hoặc đã hết hạn"));

        PasswordReset validReset = passwordResetRepository.findAll().stream()
                .filter(r -> r.getUserID() != null && r.getUserID().getId().equals(user.getId()))
                .filter(r -> otpCode.equals(r.getOTPCode()))
                .filter(r -> Boolean.FALSE.equals(r.getIsUsed()) || r.getIsUsed() == null)
                .filter(r -> r.getExpiresAt() != null && r.getExpiresAt().isAfter(Instant.now()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("OTP không hợp lệ hoặc đã hết hạn"));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        validReset.setIsUsed(true);
        passwordResetRepository.save(validReset);
    }

    private Optional<User> findByIdentifier(String identifier) {
        return userRepository.findOneByEmailIgnoreCase(identifier)
                .or(() -> userRepository.findOneByPhone(identifier));
    }

    private String generateOtp() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    /** Đổi mật khẩu khi đã đăng nhập (khác Forgot Password — cần đúng mật khẩu hiện tại). */
    @Transactional
    public void changePassword(Integer userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }
}
