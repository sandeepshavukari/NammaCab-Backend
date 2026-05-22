package com.cts.controller;

import com.cts.dto.*;
import com.cts.service.*;
import com.cts.service.AuthService;
import com.cts.service.EmailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@Tag(name = "User Management", description = "APIs for user registration, login and authentication")
public class AuthController {

    private final AuthService authService;
    private final EmailService emailService;

    public AuthController(AuthService authService, EmailService emailService) {
        this.authService = authService;
        this.emailService = emailService;
    }

    @Operation(summary = "Register a new user", description = "Register as CUSTOMER, DRIVER or ADMIN")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User registered successfully"),
            @ApiResponse(responseCode = "400", description = "Email already exists or validation error")
    })
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest regDto) {
        return ResponseEntity.ok(authService.registerUser(regDto));
    }

    @Operation(summary = "Login user", description = "Returns JWT access token and refresh token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login successful"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest loginDto) {
        return ResponseEntity.ok(authService.loginUser(loginDto));
    }

    @Operation(summary = "Forgot password", description = "Sends password reset link to email")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reset link sent"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @PostMapping("/forgot-password")
    public ResponseEntity<String> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        String resetLink = authService.forgotPassword(request);
        emailService.sendPasswordResetEmail(request.getEmail(), resetLink);
        return ResponseEntity.ok("Password reset link sent to your email!");
    }

    @Operation(summary = "Reset password", description = "Reset password using token from email")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired token")
    })
    @PostMapping("/reset-password")
    public ResponseEntity<String> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @Operation(summary = "Refresh token", description = "Get new access token using refresh token")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @Operation(summary = "Logout", description = "Logout from current device")
    @SecurityRequirement(name = "Bearer Token")
    @PostMapping("/logout")
    public ResponseEntity<String> logout(@RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.logout(request));
    }

    @Operation(summary = "Logout all devices", description = "Logout from all devices")
    @SecurityRequirement(name = "Bearer Token")
    @PostMapping("/logout-all")
    public ResponseEntity<String> logoutAll() {
        String email = org.springframework.security.core.context
                .SecurityContextHolder.getContext()
                .getAuthentication().getName();
        return ResponseEntity.ok(authService.logoutAll(email));
    }

    @Operation(summary = "Get user by ID", description = "Used by other services via Feign Client")
    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long userId) {
        return ResponseEntity.ok(authService.getUserById(userId));
    }

    @Operation(summary = "Get user by email", description = "Used by other services via Feign Client")
    @GetMapping("/email/{email}")
    public ResponseEntity<UserResponse> getUserByEmail(@PathVariable String email) {
        return ResponseEntity.ok(authService.getUserByEmail(email));
    }
    @Operation(summary = "Get my profile", description = "Get the logged-in user's profile details")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile fetched successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - token missing or invalid")
    })
    @SecurityRequirement(name = "Bearer Token")
    @GetMapping("/profile")
    public ResponseEntity<UserResponse> getProfile(
            @RequestHeader("X-User-Email") String email) {
        return ResponseEntity.ok(authService.getUserByEmail(email));
    }
    @Operation(summary = "Update profile", description = "Update name and phone number")
    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            @RequestHeader("X-User-Email") String email) {
        return ResponseEntity.ok(authService.updateProfile(request, email));
    }
    @Operation(summary = "Get total users", description = "Admin only - get total number of users")
    @GetMapping("/count")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Long> getTotalUsers() {
        return ResponseEntity.ok(authService.getTotalUsers());
    }

    @Operation(summary = "Get total customers", description = "Admin only")
    @GetMapping("/count/customers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Long> getTotalCustomers() {
        return ResponseEntity.ok(authService.getTotalCustomers());
    }

    @Operation(summary = "Get total drivers", description = "Admin only")
    @GetMapping("/count/drivers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Long> getTotalDrivers() {
        return ResponseEntity.ok(authService.getTotalDrivers());
    }
}