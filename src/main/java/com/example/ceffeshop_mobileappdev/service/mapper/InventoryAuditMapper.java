package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.InventoryAudit;
import com.example.ceffeshop_mobileappdev.service.dto.InventoryAuditDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface InventoryAuditMapper {

    @Mapping(source = "branchID.id", target = "branchId")
    @Mapping(source = "managerID.id", target = "managerId")
    InventoryAuditDTO toDto(InventoryAudit entity);

    @Mapping(source = "branchId", target = "branchID.id")
    @Mapping(source = "managerId", target = "managerID.id")
    InventoryAudit toEntity(InventoryAuditDTO dto);
}
