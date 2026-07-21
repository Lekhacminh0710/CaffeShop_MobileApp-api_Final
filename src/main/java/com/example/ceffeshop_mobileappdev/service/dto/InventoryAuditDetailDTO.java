package com.example.ceffeshop_mobileappdev.service.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class InventoryAuditDetailDTO {
    private Integer auditId;
    private Integer ingredientId;
    private String ingredientName;
    private String unitType;
    private BigDecimal systemStock;
    private BigDecimal actualStock;
    private BigDecimal variance;
    private String reasonCode;
    private String notes;
}
