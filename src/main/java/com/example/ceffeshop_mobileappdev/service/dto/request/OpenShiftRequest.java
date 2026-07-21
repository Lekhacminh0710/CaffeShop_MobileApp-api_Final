package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class OpenShiftRequest {

    @NotNull(message = "Vui lòng chọn chi nhánh")
    private Integer branchId;

    @NotNull(message = "Vui lòng nhập số dư đầu ca")
    private BigDecimal openingBalance;
}
