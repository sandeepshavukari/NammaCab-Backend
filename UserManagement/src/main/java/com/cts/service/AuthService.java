package com.cts.service;

import com.cts.dto.*;
import com.cts.entity.PasswordResetToken;
import com.cts.entity.RefreshToken;
import com.cts.entity.Role;
import com.cts.entity.User;
import com.cts.exception.InvalidCredentialsException;
import com.cts.exception.UserAlreadyExistsException;
import com.cts.exception.UserNotFoundException;
import com.cts.repository.PasswordResetTokenRepository;
import com.cts.repository.RefreshTokenRepository;
import com.cts.repository.UserRepository;
import com.cts.security.JwtUtils;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder encoder;
    private final JwtUtils jwtUtils;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailService emailService;
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.reset-password-url}")
    private String resetPasswordUrl;

    public AuthService(UserRepository userRepository,
                       BCryptPasswordEncoder encoder,
                       JwtUtils jwtUtils,
                       PasswordResetTokenRepository tokenRepository,
                       EmailService emailService,
                       RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.encoder = encoder;
        this.jwtUtils = jwtUtils;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    public String registerUser(RegisterRequest regDto) {
        log.info("Registering user with email: {}", regDto.getEmail());

        if (userRepository.findByEmail(regDto.getEmail()).isPresent()) {
            log.warn("Registration failed - email already exists: {}", regDto.getEmail());
            throw new UserAlreadyExistsException("Email is already registered!");
        }

        User user = new User();
        user.setName(regDto.getName());
        user.setEmail(regDto.getEmail().trim());
        user.setPhone(regDto.getPhone());
        user.setRole(regDto.getRole());
        user.setPassword(encoder.encode(regDto.getPassword()));
        userRepository.save(user);

        log.info("User registered successfully with email: {}", regDto.getEmail());
        return "User registered successfully!";
    }

    @Transactional
    public AuthResponse loginUser(LoginRequest loginDto) {
        log.info("Login attempt for email: {}", loginDto.getEmail());

        User user = userRepository.findByEmail(loginDto.getEmail().trim())
                .orElseThrow(() -> {
                    log.warn("Login failed - user not found: {}", loginDto.getEmail());
                    return new UserNotFoundException("User not found");
                });

        if (encoder.matches(loginDto.getPassword(), user.getPassword())) {
            String accessToken = jwtUtils.generateToken(
                    user.getEmail(), user.getRole().name(), user.getUserId());
            String refreshTokenStr = jwtUtils.generateRefreshToken();

            refreshTokenRepository.deleteByUserId(user.getUserId());

            RefreshToken refreshToken = new RefreshToken();
            refreshToken.setToken(refreshTokenStr);
            refreshToken.setUserId(user.getUserId());
            refreshToken.setExpiresAt(LocalDateTime.now().plusDays(7));
            refreshToken.setRevoked(false);
            refreshTokenRepository.save(refreshToken);

            log.info("Login successful for email: {}", loginDto.getEmail());
            return new AuthResponse(accessToken, refreshTokenStr,
                    user.getRole(), "Login successful!", user.getUserId(), user.getEmail(), user.getName());
        }

        log.warn("Login failed - invalid credentials for email: {}", loginDto.getEmail());
        throw new InvalidCredentialsException("Invalid Credentials");
    }

    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        log.info("Refresh token request received");

        RefreshToken savedToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> {
                    log.warn("Refresh token not found");
                    return new RuntimeException("Invalid refresh token. Please login again.");
                });

        if (savedToken.isRevoked()) {
            log.warn("Refresh token is revoked");
            throw new RuntimeException("Refresh token has been revoked. Please login again.");
        }

        if (savedToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Refresh token expired");
            refreshTokenRepository.delete(savedToken);
            throw new RuntimeException("Refresh token expired. Please login again.");
        }

        User user = userRepository.findById(savedToken.getUserId())
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        String newAccessToken = jwtUtils.generateToken(
                user.getEmail(), user.getRole().name(), user.getUserId());

        log.info("Token refreshed successfully for email: {}", user.getEmail());
        return new AuthResponse(newAccessToken, request.getRefreshToken(),
                user.getRole(), "Token refreshed successfully!", user.getUserId(), user.getEmail(), user.getName());
    }

    @Transactional
    public String logout(RefreshTokenRequest request) {
        log.info("Logout request received");

        RefreshToken savedToken = refreshTokenRepository.findByToken(
                        request.getRefreshToken())
                .orElseThrow(() -> {
                    log.warn("Logout failed - invalid refresh token");
                    return new RuntimeException("Invalid refresh token");
                });

        savedToken.setRevoked(true);
        refreshTokenRepository.save(savedToken);

        log.info("Logout successful");
        return "Logged out successfully!";
    }

    @Transactional
    public String logoutAll(String email) {
        log.info("Logout all devices request for email: {}", email);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        refreshTokenRepository.deleteByUserId(user.getUserId());

        log.info("Logged out from all devices for email: {}", email);
        return "Logged out from all devices successfully!";
    }

    @Transactional
    public String forgotPassword(ForgotPasswordRequest request) {
        log.info("Forgot password request for email: {}", request.getEmail());

        User user = userRepository.findByEmail(request.getEmail().trim())
                .orElseThrow(() -> {
                    log.warn("Forgot password - user not found: {}", request.getEmail());
                    return new UserNotFoundException("No account found with this email");
                });

        tokenRepository.deleteByUserUserId(user.getUserId());

        String resetToken = UUID.randomUUID().toString();
        String resetLink = resetPasswordUrl + "?token=" + resetToken;

        PasswordResetToken passwordResetToken = new PasswordResetToken();
        passwordResetToken.setToken(resetToken);
        passwordResetToken.setUser(user);
        passwordResetToken.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        passwordResetToken.setUsed(false);
        tokenRepository.save(passwordResetToken);

        log.info("Password reset token generated for email: {}", request.getEmail());
        return resetLink;
    }

    @Transactional
    public String resetPassword(ResetPasswordRequest request) {
        log.info("Reset password request received");

        PasswordResetToken resetToken = tokenRepository.findByToken(request.getToken())
                .orElseThrow(() -> {
                    log.warn("Reset password - invalid token");
                    return new RuntimeException("Invalid or expired reset token");
                });

        if (resetToken.isUsed()) {
            log.warn("Reset password - token already used");
            throw new RuntimeException("Reset token has already been used");
        }

        if (resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Reset password - token expired");
            throw new RuntimeException("Reset token has expired. Please request a new one");
        }

        User user = resetToken.getUser();
        user.setPassword(encoder.encode(request.getNewPassword()));
        userRepository.save(user);
        resetToken.setUsed(true);
        tokenRepository.save(resetToken);

        log.info("Password reset successfully for user: {}", user.getEmail());
        return "Password reset successfully!";
    }

    public UserResponse getUserById(Long userId) {
        log.info("Fetching user by id: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("User not found with id: {}", userId);
                    return new UserNotFoundException("User not found");
                });

        UserResponse response = new UserResponse();
        response.setUserId(user.getUserId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setRole(user.getRole());

        log.info("User fetched successfully with id: {}", userId);
        return response;
    }

    public UserResponse getUserByEmail(String email) {
        log.info("Fetching user by email: {}", email);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.warn("User not found with email: {}", email);
                    return new UserNotFoundException("User not found");
                });

        UserResponse response = new UserResponse();
        response.setUserId(user.getUserId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setRole(user.getRole());

        log.info("User fetched successfully with email: {}", email);
        return response;
    }

    @Scheduled(fixedRate = 86400000)
    @Transactional
    public void cleanupExpiredTokens() {
        log.info("Cleaning up expired refresh tokens");
        refreshTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now());
        log.info("Expired refresh tokens cleaned up successfully");
    }
    @Transactional
    public UserResponse updateProfile(UpdateProfileRequest request, String email) {
        log.info("Updating profile for email: {}", email);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        user.setName(request.getName());
        user.setPhone(request.getPhone());
        User updated = userRepository.save(user);

        log.info("Profile updated successfully for email: {}", email);

        UserResponse response = new UserResponse();
        response.setUserId(updated.getUserId());
        response.setName(updated.getName());
        response.setEmail(updated.getEmail());
        response.setPhone(updated.getPhone());
        response.setRole(updated.getRole());
        return response;
    }

    public long getTotalUsers() {
        log.info("Fetching total user count");
        return userRepository.count();
    }

    public long getTotalCustomers() {
        return userRepository.countByRole(Role.CUSTOMER);
    }
    // total customers

    public long getTotalDrivers() {
        return userRepository.countByRole(Role.DRIVER);   // total drivers
    }
}