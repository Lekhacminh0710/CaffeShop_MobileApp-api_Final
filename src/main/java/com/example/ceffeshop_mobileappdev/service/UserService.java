package com.example.ceffeshop_mobileappdev.service;

import com.example.ceffeshop_mobileappdev.service.dto.UserDTO;

public interface UserService {
    UserDTO createUser(UserDTO request);
    UserDTO updateUser(Integer id, UserDTO request);
    UserDTO setStatus(Integer id, String status);
}
