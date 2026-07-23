package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.CustomizationGroup;
import com.example.ceffeshop_mobileappdev.entity.MenuItem;
import com.example.ceffeshop_mobileappdev.entity.MenuItemCustomization;
import com.example.ceffeshop_mobileappdev.entity.MenuItemCustomizationId;
import com.example.ceffeshop_mobileappdev.repository.BranchMenuItemRepository;
import com.example.ceffeshop_mobileappdev.repository.CustomizationGroupRepository;
import com.example.ceffeshop_mobileappdev.repository.CustomizationOptionRepository;
import com.example.ceffeshop_mobileappdev.repository.MenuItemCustomizationRepository;
import com.example.ceffeshop_mobileappdev.repository.MenuItemRepository;
import com.example.ceffeshop_mobileappdev.security.AuthoritiesConstants;
import com.example.ceffeshop_mobileappdev.service.MenuItemService;
import com.example.ceffeshop_mobileappdev.service.MenuItemQueryService;
import com.example.ceffeshop_mobileappdev.service.criteria.MenuItemCriteria;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.MenuItemDTO;
import com.example.ceffeshop_mobileappdev.service.dto.MenuItemDetailDTO;
import com.example.ceffeshop_mobileappdev.service.mapper.MenuItemMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/menu-items")
@RequiredArgsConstructor
public class MenuItemController {

    private final MenuItemService menuItemService;
    private final MenuItemQueryService menuItemQueryService;
    private final BranchMenuItemRepository branchMenuItemRepository;
    private final MenuItemCustomizationRepository menuItemCustomizationRepository;
    private final CustomizationOptionRepository customizationOptionRepository;
    private final MenuItemRepository menuItemRepository;
    private final CustomizationGroupRepository customizationGroupRepository;
    private final MenuItemMapper menuItemMapper;

    @GetMapping
    public ResponseEntity<ApiResponse<List<MenuItemDTO>>> getAllMenuItems(MenuItemCriteria criteria) {
        List<MenuItemDTO> items = menuItemQueryService.findByCriteria(criteria);
        return ResponseEntity.ok(ApiResponse.success(items, "Lấy danh sách món thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MenuItemDTO>> getMenuItem(@PathVariable("id") Integer id) {
        return menuItemService.findOne(id)
                .map(itemDTO -> ResponseEntity.ok(ApiResponse.success(itemDTO, "Lấy thông tin món thành công")))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("Không tìm thấy món với id: " + id)));
    }

    // BR-12: thêm món mới chỉ dành riêng cho Admin.
    @PostMapping
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<MenuItemDTO>> createMenuItem(@Valid @RequestBody MenuItemDTO menuItemDTO) {
        if (menuItemDTO.getId() != null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Một món mới không được phép có ID trước"));
        }
        MenuItemDTO result = menuItemService.save(menuItemDTO);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(result, "Tạo món mới thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<MenuItemDTO>> updateMenuItem(
            @PathVariable("id") Integer id,
            @Valid @RequestBody MenuItemDTO menuItemDTO
    ) {
        if (menuItemDTO.getId() == null) {
            menuItemDTO.setId(id);
        } else if (!menuItemDTO.getId().equals(id)) {
            return ResponseEntity.badRequest().body(ApiResponse.error("ID trong URL và Request Body không khớp"));
        }

        if (menuItemService.findOne(id).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Không tìm thấy món với id: " + id));
        }

        MenuItemDTO result = menuItemService.save(menuItemDTO);
        return ResponseEntity.ok(ApiResponse.success(result, "Cập nhật món thành công"));
    }

    // BR-12: xoá (soft-delete) món chỉ dành riêng cho Admin.
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> deleteMenuItem(@PathVariable("id") Integer id) {
        if (menuItemService.findOne(id).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Không tìm thấy món với id: " + id));
        }
        menuItemService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Xóa món thành công"));
    }

    // --- Endpoint: Lấy menu theo chi nhánh ---
    @GetMapping({"/branch/{branchId}", "/by-branch/{branchId}"})
    public ResponseEntity<ApiResponse<List<MenuItemDTO>>> getMenuByBranch(@PathVariable Integer branchId) {
        List<MenuItem> branchItems = branchMenuItemRepository.findAvailableMenuItemsByBranchId(branchId);
        List<MenuItemDTO> allItems = menuItemQueryService.findByCriteria(new MenuItemCriteria());

        if (branchItems == null || branchItems.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(allItems, "Lấy menu chi nhánh thành công"));
        }

        // Hợp nhất danh sách món thuộc chi nhánh + các món mới chưa gán chi nhánh để hiển thị đầy đủ
        List<MenuItemDTO> branchDTOs = branchItems.stream().map(menuItemMapper::toDto).toList();
        java.util.Set<Integer> branchItemIds = branchDTOs.stream().map(MenuItemDTO::getId).collect(java.util.stream.Collectors.toSet());

        java.util.List<MenuItemDTO> resultList = new java.util.ArrayList<>(branchDTOs);
        for (MenuItemDTO dto : allItems) {
            if (!branchItemIds.contains(dto.getId())) {
                resultList.add(dto);
            }
        }

        return ResponseEntity.ok(ApiResponse.success(resultList, "Lấy menu theo chi nhánh thành công"));
    }

    // --- Endpoint: Chi tiết 1 món + customizations ---
    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse<MenuItemDetailDTO>> getMenuItemDetail(@PathVariable Integer id) {
        return menuItemService.findOne(id)
            .map(itemDTO -> {
                MenuItemDetailDTO detail = new MenuItemDetailDTO();
                detail.setId(itemDTO.getId());
                detail.setName(itemDTO.getName());
                detail.setDescription(itemDTO.getDescription());
                detail.setBasePrice(itemDTO.getBasePrice());
                detail.setImageUrl(itemDTO.getImageUrl());
                detail.setStatus(itemDTO.getStatus());
                detail.setCategoryId(itemDTO.getCategoryId());
                detail.setCategoryName(itemDTO.getCategoryName());

                // Load customization groups
                List<CustomizationGroup> groups = menuItemCustomizationRepository.findGroupsByMenuItemId(id);
                List<MenuItemDetailDTO.CustomizationGroupDetailDTO> groupDTOs = groups.stream().map(group -> {
                    MenuItemDetailDTO.CustomizationGroupDetailDTO gDTO = new MenuItemDetailDTO.CustomizationGroupDetailDTO();
                    gDTO.setGroupId(group.getId());
                    gDTO.setGroupName(group.getGroupName());
                    gDTO.setMinSelect(group.getMinSelect());
                    gDTO.setMaxSelect(group.getMaxSelect());

                    // Load options for each group
                    List<MenuItemDetailDTO.CustomizationOptionDetailDTO> optionDTOs =
                        customizationOptionRepository.findByGroupID(group).stream()
                            .filter(opt -> Boolean.TRUE.equals(opt.getIsAvailable()))
                            .map(opt -> {
                                MenuItemDetailDTO.CustomizationOptionDetailDTO oDTO = new MenuItemDetailDTO.CustomizationOptionDetailDTO();
                                oDTO.setOptionId(opt.getId());
                                oDTO.setOptionName(opt.getOptionName());
                                oDTO.setExtraPrice(opt.getExtraPrice());
                                oDTO.setIsAvailable(opt.getIsAvailable());
                                return oDTO;
                            }).toList();
                    gDTO.setOptions(optionDTOs);
                    return gDTO;
                }).toList();

                detail.setCustomizationGroups(groupDTOs);
                return ResponseEntity.ok(ApiResponse.success(detail, "Lấy chi tiết món thành công"));
            })
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Không tìm thấy món với id: " + id)));
    }

    // --- Endpoint: Gắn một nhóm tùy chọn (Size/Đường/Đá/Topping) vào món ---
    @PostMapping("/{menuItemId}/customization-groups/{groupId}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> linkCustomizationGroup(
            @PathVariable Integer menuItemId,
            @PathVariable Integer groupId
    ) {
        MenuItem menuItem = menuItemRepository.findById(menuItemId).orElse(null);
        if (menuItem == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Không tìm thấy món với id: " + menuItemId));
        }
        CustomizationGroup group = customizationGroupRepository.findById(groupId).orElse(null);
        if (group == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Không tìm thấy nhóm tùy chọn với id: " + groupId));
        }

        try {
            menuItemCustomizationRepository.insertNative(groupId, menuItemId);
        } catch (Exception e) {
            try {
                menuItemCustomizationRepository.insertNativeDual(groupId, menuItemId);
            } catch (Exception ignored) {}
        }
        return ResponseEntity.ok(ApiResponse.success(null, "Gắn nhóm tùy chọn vào món thành công"));
    }

    // --- Endpoint: Gỡ một nhóm tùy chọn khỏi món ---
    @DeleteMapping("/{menuItemId}/customization-groups/{groupId}")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.MANAGER + "','" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<ApiResponse<Void>> unlinkCustomizationGroup(
            @PathVariable Integer menuItemId,
            @PathVariable Integer groupId
    ) {
        menuItemCustomizationRepository.deleteNative(groupId, menuItemId);
        return ResponseEntity.ok(ApiResponse.success(null, "Gỡ nhóm tùy chọn khỏi món thành công"));
    }
}
