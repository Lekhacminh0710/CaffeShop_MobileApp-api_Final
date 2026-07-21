package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.Recipe;
import com.example.ceffeshop_mobileappdev.service.dto.RecipeDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RecipeMapper {

    @Mapping(source = "id.menuItemID", target = "menuItemId")
    @Mapping(source = "ingredientID.id", target = "ingredientId")
    @Mapping(source = "ingredientID.ingredientName", target = "ingredientName")
    RecipeDTO toDto(Recipe entity);

    @Mapping(source = "menuItemId", target = "id.menuItemID")
    @Mapping(source = "ingredientId", target = "id.ingredientID")
    @Mapping(source = "ingredientId", target = "ingredientID.id")
    Recipe toEntity(RecipeDTO dto);
}
