package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** UC-AUTH-03 bước 1: khách nhập email hoặc số điện thoại để nhận OTP. */
@Data
public class ForgotPasswordInitRequest {

    @NotBlank(message = "Vui lòng nhập email hoặc số điện thoại")
    private String identifier;
}
