package com.example.ceffeshop_mobileappdev.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateInventoryAuditRequest {

    @NotNull(message = "Vui lòng chọn chi nhánh")
    private Integer branchId;
}
