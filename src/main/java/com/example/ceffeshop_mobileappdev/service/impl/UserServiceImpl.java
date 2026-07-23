package com.example.ceffeshop_mobileappdev.service.impl;

import com.example.ceffeshop_mobileappdev.entity.Role;
import com.example.ceffeshop_mobileappdev.entity.User;
import com.example.ceffeshop_mobileappdev.repository.RoleRepository;
import com.example.ceffeshop_mobileappdev.repository.UserRepository;
import com.example.ceffeshop_mobileappdev.service.UserService;
import com.example.ceffeshop_mobileappdev.service.dto.UserDTO;
import com.example.ceffeshop_mobileappdev.service.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

import com.example.ceffeshop_mobileappdev.entity.Branch;
import com.example.ceffeshop_mobileappdev.entity.UserBranch;
import com.example.ceffeshop_mobileappdev.entity.UserBranchId;
import com.example.ceffeshop_mobileappdev.repository.BranchRepository;
import com.example.ceffeshop_mobileappdev.repository.UserBranchRepository;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final UserBranchRepository userBranchRepository;
    private final BranchRepository branchRepository;

    private UserDTO toUserDTOWithBranch(User user) {
        UserDTO dto = userMapper.toDto(user);
        userBranchRepository.findFirstById_UserID(user.getId())
                .ifPresent(ub -> dto.setBranchId(ub.getBranchID().getId()));
        return dto;
    }

    @Override
    @Transactional
    public UserDTO createUser(UserDTO request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email đã tồn tại trong hệ thống");
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new RuntimeException("Số điện thoại đã tồn tại trong hệ thống");
        }

        Role role = roleRepository.findById(request.getRoleId() != null ? request.getRoleId() : 5)
                .orElseThrow(() -> new RuntimeException("Role không tồn tại"));

        User user = new User();
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRoleID(role);
        user.setStatus("Active");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());

        User savedUser = userRepository.save(user);

        if (request.getBranchId() != null) {
            Branch branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new RuntimeException("Chi nhánh không tồn tại"));
            UserBranch ub = new UserBranch();
            UserBranchId ubId = new UserBranchId();
            ubId.setUserID(savedUser.getId());
            ubId.setBranchID(branch.getId());
            ub.setId(ubId);
            ub.setUserID(savedUser);
            ub.setBranchID(branch);
            ub.setAssignedAt(Instant.now());
            userBranchRepository.save(ub);
        }

        return toUserDTOWithBranch(savedUser);
    }

    @Override
    @Transactional
    public UserDTO updateUser(Integer id, UserDTO request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        if (request.getEmail() != null && !request.getEmail().equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email đã tồn tại trong hệ thống");
        }
        if (request.getPhone() != null && !request.getPhone().equals(user.getPhone())
                && userRepository.existsByPhone(request.getPhone())) {
            throw new RuntimeException("Số điện thoại đã tồn tại trong hệ thống");
        }

        if (request.getFullName() != null) user.setFullName(request.getFullName());
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getPhone() != null) user.setPhone(request.getPhone());
        if (request.getRoleId() != null) {
            Role role = roleRepository.findById(request.getRoleId())
                    .orElseThrow(() -> new RuntimeException("Role không tồn tại"));
            user.setRoleID(role);
        }
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);

        if (request.getBranchId() != null) {
            Branch branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new RuntimeException("Chi nhánh không tồn tại"));

            userBranchRepository.findFirstById_UserID(id).ifPresentOrElse(ub -> {
                if (!ub.getBranchID().getId().equals(request.getBranchId())) {
                    userBranchRepository.delete(ub);
                    userBranchRepository.flush();

                    UserBranch newUb = new UserBranch();
                    UserBranchId newUbId = new UserBranchId();
                    newUbId.setUserID(id);
                    newUbId.setBranchID(branch.getId());
                    newUb.setId(newUbId);
                    newUb.setUserID(saved);
                    newUb.setBranchID(branch);
                    newUb.setAssignedAt(Instant.now());
                    userBranchRepository.save(newUb);
                }
            }, () -> {
                UserBranch newUb = new UserBranch();
                UserBranchId newUbId = new UserBranchId();
                newUbId.setUserID(id);
                newUbId.setBranchID(branch.getId());
                newUb.setId(newUbId);
                newUb.setUserID(saved);
                newUb.setBranchID(branch);
                newUb.setAssignedAt(Instant.now());
                userBranchRepository.save(newUb);
            });
        }

        return toUserDTOWithBranch(saved);
    }

    /** BR-13: Admin khoá/mở tài khoản Manager/Staff toàn hệ thống (không xoá cứng). */
    @Override
    @Transactional
    public UserDTO setStatus(Integer id, String status) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));
        user.setStatus(status);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        return toUserDTOWithBranch(saved);
    }
}
