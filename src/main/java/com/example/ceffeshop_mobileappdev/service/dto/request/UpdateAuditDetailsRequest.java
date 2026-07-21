package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class UpdateAuditDetailsRequest {

    @NotEmpty(message = "Danh sách dòng kiểm kê không được để trống")
    @Valid
    private List<Line> lines;

    @Data
    public static class Line {
        @NotNull
        private Integer ingredientId;

        @NotNull(message = "Vui lòng nhập số lượng thực đếm")
        private BigDecimal actualStock;

        private String reasonCode;
        private String notes;
    }
}
