package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.Ingredient;
import com.example.ceffeshop_mobileappdev.repository.IngredientRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/ingredients")
@RequiredArgsConstructor
public class IngredientController {

    private final IngredientRepository ingredientRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Ingredient>>> getAllIngredients() {
        List<Ingredient> list = ingredientRepository.findAll();
        return ResponseEntity.ok(ApiResponse.success(list, "Lấy danh sách nguyên liệu thành công"));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Ingredient>> createIngredient(@Valid @RequestBody IngredientRequest request) {
        Ingredient ingredient = new Ingredient();
        ingredient.setIngredientName(request.getIngredientName());
        ingredient.setUnitType(request.getUnitType());
        ingredient.setCreatedAt(Instant.now());
        Ingredient saved = ingredientRepository.save(ingredient);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(saved, "Thêm nguyên liệu thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Ingredient>> updateIngredient(@PathVariable Integer id, @Valid @RequestBody IngredientRequest request) {
        Ingredient ingredient = ingredientRepository.findById(id).orElse(null);
        if (ingredient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy nguyên liệu với id: " + id));
        }
        ingredient.setIngredientName(request.getIngredientName());
        ingredient.setUnitType(request.getUnitType());
        Ingredient saved = ingredientRepository.save(ingredient);
        return ResponseEntity.ok(ApiResponse.success(saved, "Cập nhật nguyên liệu thành công"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> deleteIngredient(@PathVariable Integer id) {
        if (ingredientRepository.findById(id).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy nguyên liệu với id: " + id));
        }
        ingredientRepository.deleteById(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Xóa nguyên liệu thành công"));
    }

    @Data
    public static class IngredientRequest {
        @NotBlank(message = "Tên nguyên liệu không được để trống")
        private String ingredientName;

        @NotBlank(message = "Đơn vị tính không được để trống")
        private String unitType;
    }
}
