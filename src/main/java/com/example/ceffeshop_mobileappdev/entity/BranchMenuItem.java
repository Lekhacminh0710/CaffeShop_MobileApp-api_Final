package com.example.ceffeshop_mobileappdev.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

@Getter
@Setter
@Entity
@Table(name = "BranchMenuItems")
public class BranchMenuItem {
    @EmbeddedId
    private BranchMenuItemId id;

    // Chỉ load lazy để đọc, KHÔNG để Hibernate ghi lại (id đã giữ khoá chính)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "BranchID", insertable = false, updatable = false)
    private Branch branchID;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MenuItemID", insertable = false, updatable = false)
    private MenuItem menuItemID;

    @ColumnDefault("1")
    @Column(name = "IsAvailable")
    private Boolean isAvailable;


}