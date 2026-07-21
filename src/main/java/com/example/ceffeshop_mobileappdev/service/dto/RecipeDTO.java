package com.example.ceffeshop_mobileappdev.service.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class RecipeDTO {
    @NotNull(message = "Vui lòng chọn món")
    private Integer menuItemId;

    @NotNull(message = "Vui lòng chọn nguyên liệu")
    private Integer ingredientId;

    private String ingredientName;

    @NotNull(message = "Vui lòng nhập định lượng chuẩn")
    private BigDecimal standardQuantity;
}
