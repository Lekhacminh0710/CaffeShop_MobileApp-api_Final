package com.example.ceffeshop_mobileappdev.repository;

import com.example.ceffeshop_mobileappdev.entity.CustomerReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerReviewRepository extends JpaRepository<CustomerReview, Integer>, JpaSpecificationExecutor<CustomerReview> {
    Optional<CustomerReview> findByOrderID_Id(Integer orderId);
    List<CustomerReview> findByCustomerID_Id(Integer customerId, Sort sort);
    List<CustomerReview> findByOrderID_BranchID_Id(Integer branchId, Sort sort);
}
