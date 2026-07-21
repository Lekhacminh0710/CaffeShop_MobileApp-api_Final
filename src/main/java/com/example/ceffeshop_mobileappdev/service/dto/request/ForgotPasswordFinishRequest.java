package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** UC-AUTH-03 bước cuối: xác nhận OTP + đặt mật khẩu mới trong 1 lần gọi. */
@Data
public class ForgotPasswordFinishRequest {

    @NotBlank(message = "Vui lòng nhập email hoặc số điện thoại")
    private String identifier;

    @NotBlank(message = "Vui lòng nhập mã OTP")
    @Size(min = 6, max = 6, message = "Mã OTP gồm 6 chữ số")
    private String otpCode;

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 8, max = 32, message = "Mật khẩu phải từ 8-32 ký tự")
    private String newPassword;
}
