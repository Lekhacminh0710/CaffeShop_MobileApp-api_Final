package com.example.ceffeshop_mobileappdev.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "MenuItemCustomizations")
public class MenuItemCustomization {
    @EmbeddedId
    private MenuItemCustomizationId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MenuItemID", insertable = false, updatable = false)
    private MenuItem menuItemID;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "GroupID", insertable = false, updatable = false)
    private CustomizationGroup groupID;

}