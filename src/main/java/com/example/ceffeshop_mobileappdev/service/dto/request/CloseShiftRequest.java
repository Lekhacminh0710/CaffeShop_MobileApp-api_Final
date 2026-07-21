package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CloseShiftRequest {

    @NotNull(message = "Vui lòng nhập số dư thực đếm cuối ca")
    private BigDecimal actualBalance;
}
