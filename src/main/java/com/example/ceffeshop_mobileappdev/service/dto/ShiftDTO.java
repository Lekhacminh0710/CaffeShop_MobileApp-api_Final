package com.example.ceffeshop_mobileappdev.service.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.Instant;

@Data
public class ShiftDTO {
    private Integer id;
    private Integer branchId;
    private Integer cashierId;
    private Instant startTime;
    private Instant endTime;
    private BigDecimal openingBalance;
    private BigDecimal closingBalance;
    private BigDecimal actualBalance;
    private String status;
}
