package com.example.ceffeshop_mobileappdev.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Gửi email OTP cho luồng Forgot Password (UC-AUTH-03).
 * Nếu SMTP chưa được cấu hình thật (application.properties) hoặc gửi thất bại,
 * KHÔNG chặn luồng nghiệp vụ chính: log rõ OTP ra console để vẫn demo/test được.
 */
@Service
@RequiredArgsConstructor
public class MailService {

    private static final Logger LOG = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender javaMailSender;

    @Value("${mail.from:CaffeShop <no-reply@caffeshop.local>}")
    private String from;

    public void sendOtpEmail(String toEmail, String fullName, String otpCode) {
        String subject = "[CaffeShop] Mã OTP đặt lại mật khẩu";
        String text = String.format(
                "Xin chào %s,%n%n" +
                "Mã OTP đặt lại mật khẩu của bạn là: %s%n" +
                "Mã có hiệu lực trong 10 phút và chỉ dùng được 1 lần.%n%n" +
                "Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng bỏ qua email này.%n%n" +
                "— CaffeShop",
                fullName, otpCode);

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(toEmail);
            message.setSubject(subject);
            message.setText(text);
            javaMailSender.send(message);
            LOG.info("Đã gửi email OTP tới {}", toEmail);
        } catch (Exception e) {
            LOG.warn("Không gửi được email OTP thật (SMTP chưa cấu hình?). Fallback log ra console. Lỗi: {}", e.getMessage());
            LOG.warn(">>> [DEV FALLBACK] OTP cho {} ({}): {}", toEmail, fullName, otpCode);
        }
    }
}
