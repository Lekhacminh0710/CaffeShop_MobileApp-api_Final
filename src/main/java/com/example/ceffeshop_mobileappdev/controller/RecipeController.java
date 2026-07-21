package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.RecipeId;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.RecipeService;
import com.example.ceffeshop_mobileappdev.service.RecipeQueryService;
import com.example.ceffeshop_mobileappdev.service.criteria.RecipeCriteria;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.RecipeDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * UC-ADM-02 Global Menu & Recipe Blueprint (mục 3.5.2 SRS) — công thức nguyên liệu chuẩn/1 ly.
 * Chỉ Manager/Admin được thêm/sửa/xoá (BR-12).
 */
@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService recipeService;
    private final RecipeQueryService recipeQueryService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecipeDTO>>> getAllRecipes(RecipeCriteria criteria) {
        List<RecipeDTO> list = recipeQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(list, "Lấy công thức thành công"));
    }

    /** Thêm dòng nguyên liệu MỚI vào công thức 1 món — báo lỗi nếu cặp (MenuItem, Ingredient) đã tồn tại. */
    @PostMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<RecipeDTO>> createRecipe(@Valid @RequestBody RecipeDTO dto) {
        RecipeId id = new RecipeId();
        id.setMenuItemID(dto.getMenuItemId());
        id.setIngredientID(dto.getIngredientId());
        if (recipeService.findOne(id).isPresent()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    "Nguyên liệu này đã có trong công thức của món — vui lòng dùng chức năng Cập nhật"));
        }
        RecipeDTO result = recipeService.save(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result, "Thêm nguyên liệu vào công thức thành công"));
    }

    /** Cập nhật định lượng chuẩn của 1 dòng công thức đã tồn tại (khoá chính: menuItemId + ingredientId). */
    @PutMapping("/{menuItemId}/{ingredientId}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<RecipeDTO>> updateRecipe(
            @PathVariable Integer menuItemId,
            @PathVariable Integer ingredientId,
            @Valid @RequestBody RecipeDTO dto) {
        RecipeId id = new RecipeId();
        id.setMenuItemID(menuItemId);
        id.setIngredientID(ingredientId);
        if (recipeService.findOne(id).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy dòng công thức này"));
        }
        dto.setMenuItemId(menuItemId);
        dto.setIngredientId(ingredientId);
        RecipeDTO result = recipeService.save(dto);
        return ResponseEntity.ok(ApiResponse.success(result, "Cập nhật công thức thành công"));
    }

    @DeleteMapping("/{menuItemId}/{ingredientId}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> deleteRecipe(@PathVariable Integer menuItemId, @PathVariable Integer ingredientId) {
        RecipeId id = new RecipeId();
        id.setMenuItemID(menuItemId);
        id.setIngredientID(ingredientId);
        if (recipeService.findOne(id).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Không tìm thấy dòng công thức này"));
        }
        recipeService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Xóa dòng công thức thành công"));
    }
}
