package com.example.ceffeshop_mobileappdev.service.mapper;

import com.example.ceffeshop_mobileappdev.entity.CustomerReview;
import com.example.ceffeshop_mobileappdev.service.dto.CustomerReviewDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CustomerReviewMapper {

    @Mapping(source = "customerID.id", target = "customerId")
    @Mapping(source = "customerID.userID.fullName", target = "customerName")
    @Mapping(source = "orderID.id", target = "orderId")
    CustomerReviewDTO toDto(CustomerReview entity);

    @Mapping(source = "customerId", target = "customerID.id")
    @Mapping(source = "orderId", target = "orderID.id")
    CustomerReview toEntity(CustomerReviewDTO dto);
}
