package com.example.ceffeshop_mobileappdev.repository;

import com.example.ceffeshop_mobileappdev.entity.MenuItemCustomization;
import com.example.ceffeshop_mobileappdev.entity.MenuItemCustomizationId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.example.ceffeshop_mobileappdev.entity.CustomizationGroup;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

@Repository
public interface MenuItemCustomizationRepository extends JpaRepository<MenuItemCustomization, MenuItemCustomizationId>, JpaSpecificationExecutor<MenuItemCustomization> {

    @Query("SELECT mc.groupID FROM MenuItemCustomization mc WHERE mc.id.menuItemID = :menuItemId")
    List<CustomizationGroup> findGroupsByMenuItemId(@Param("menuItemId") Integer menuItemId);

    @Modifying
    @Query(value = "INSERT INTO menu_item_customizations (GroupID, MenuItemID) VALUES (:groupId, :menuItemId)", nativeQuery = true)
    void insertNative(@Param("groupId") Integer groupId, @Param("menuItemId") Integer menuItemId);

    @Modifying
    @Query(value = "INSERT INTO menu_item_customizations (GroupID, MenuItemID, menu_itemid) VALUES (:groupId, :menuItemId, :menuItemId)", nativeQuery = true)
    void insertNativeDual(@Param("groupId") Integer groupId, @Param("menuItemId") Integer menuItemId);

    @Modifying
    @Query(value = "DELETE FROM menu_item_customizations WHERE (GroupID = :groupId OR groupid = :groupId) AND (MenuItemID = :menuItemId OR menu_itemid = :menuItemId)", nativeQuery = true)
    void deleteNative(@Param("groupId") Integer groupId, @Param("menuItemId") Integer menuItemId);
}
