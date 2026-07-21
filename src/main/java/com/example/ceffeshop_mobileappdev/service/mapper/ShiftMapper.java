package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.Shift;
import com.example.ceffeshop_mobileappdev.service.dto.ShiftDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ShiftMapper {

    @Mapping(source = "branchID.id", target = "branchId")
    @Mapping(source = "cashierID.id", target = "cashierId")
    ShiftDTO toDto(Shift entity);

    @Mapping(source = "branchId", target = "branchID.id")
    @Mapping(source = "cashierId", target = "cashierID.id")
    Shift toEntity(ShiftDTO dto);
}
