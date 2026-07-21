package com.example.ceffeshop_mobileappdev.controller.auth;

import com.example.ceffeshop_mobileappdev.service.RegisterService;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.UserDTO;
import com.example.ceffeshop_mobileappdev.service.dto.request.RegisterRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * UC-AUTH-02 Register (mục 3.2.2 SRS). Endpoint public, đã permitAll ở SecurityConfiguration
 * ("/api/register").
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RegisterController {

    private final RegisterService registerService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserDTO>> register(@Valid @RequestBody RegisterRequest request) {
        try {
            UserDTO created = registerService.register(request);
            // MSG04: "Account registration successful! Please log in."
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(created, "Account registration successful! Please log in."));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
