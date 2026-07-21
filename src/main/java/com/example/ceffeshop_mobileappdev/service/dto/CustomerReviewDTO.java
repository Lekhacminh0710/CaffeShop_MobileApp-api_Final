package com.example.ceffeshop_mobileappdev.service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.Instant;

@Data
public class CustomerReviewDTO {
    private Integer id;
    private Integer customerId;
    private String customerName;

    @NotNull(message = "Vui lòng chọn đơn hàng cần đánh giá")
    private Integer orderId;

    @NotNull(message = "Vui lòng chọn số sao đánh giá")
    @Min(value = 1, message = "Đánh giá tối thiểu 1 sao")
    @Max(value = 5, message = "Đánh giá tối đa 5 sao")
    private Integer rating;

    @Size(max = 500, message = "Bình luận tối đa 500 ký tự")
    private String comments;

    private Instant createdAt;
}
