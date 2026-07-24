package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.BranchInventory;
import com.example.ceffeshop_mobileappdev.service.dto.BranchInventoryDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface BranchInventoryMapper {

    @Mapping(source = "id.branchID", target = "branchId")
    @Mapping(source = "id.ingredientID", target = "ingredientId")
    @Mapping(source = "ingredientID.ingredientName", target = "ingredientName")
    @Mapping(source = "currentStock", target = "quantityAvailable")
    @Mapping(source = "updatedAt", target = "lastUpdated")
    BranchInventoryDTO toDto(BranchInventory entity);

    @Mapping(source = "branchId", target = "id.branchID")
    @Mapping(source = "ingredientId", target = "id.ingredientID")
    @Mapping(source = "quantityAvailable", target = "currentStock")
    @Mapping(source = "lastUpdated", target = "updatedAt")
    @Mapping(target = "branchID", ignore = true)
    @Mapping(target = "ingredientID", ignore = true)
    BranchInventory toEntity(BranchInventoryDTO dto);
}
