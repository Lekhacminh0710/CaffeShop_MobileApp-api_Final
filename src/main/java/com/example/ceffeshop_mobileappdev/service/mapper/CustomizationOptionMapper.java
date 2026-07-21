package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.CustomizationOption;
import com.example.ceffeshop_mobileappdev.service.dto.CustomizationOptionDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CustomizationOptionMapper {

    @Mapping(source = "groupID.id", target = "groupId")
    CustomizationOptionDTO toDto(CustomizationOption entity);

    @Mapping(source = "groupId", target = "groupID.id")
    CustomizationOption toEntity(CustomizationOptionDTO dto);
}
