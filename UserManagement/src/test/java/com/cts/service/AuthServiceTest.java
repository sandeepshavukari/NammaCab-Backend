package com.cts.service;

import com.cts.dto.*;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private BCryptPasswordEncoder encoder;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private AuthService authService;

    private User mockUser;
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        mockUser = new User();
        mockUser.setUserId(1L);
        mockUser.setName("Test User");
        mockUser.setEmail("test@gmail.com");
        mockUser.setPassword("encodedPassword");
        mockUser.setPhone("9876543210");
        mockUser.setRole(Role.CUSTOMER);

        registerRequest = new RegisterRequest();
        registerRequest.setName("Test User");
        registerRequest.setEmail("test@gmail.com");
        registerRequest.setPassword("Test@1234");
        registerRequest.setPhone("9876543210");
        registerRequest.setRole(Role.CUSTOMER);

        loginRequest = new LoginRequest();
        loginRequest.setEmail("test@gmail.com");
        loginRequest.setPassword("Test@1234");
    }

    // ==================== REGISTER TESTS ====================

    @Test
    void registerUser_Success() {
        when(userRepository.findByEmail(registerRequest.getEmail()))
                .thenReturn(Optional.empty());
        when(encoder.encode(registerRequest.getPassword()))
                .thenReturn("encodedPassword");
        when(userRepository.save(any(User.class)))
                .thenReturn(mockUser);

        String result = authService.registerUser(registerRequest);

        assertEquals("User registered successfully!", result);
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void registerUser_EmailAlreadyExists_ThrowsException() {
        when(userRepository.findByEmail(registerRequest.getEmail()))
                .thenReturn(Optional.of(mockUser));

        assertThrows(UserAlreadyExistsException.class,
                () -> authService.registerUser(registerRequest));

        verify(userRepository, never()).save(any(User.class));
    }

    // ==================== LOGIN TESTS ====================

    @Test
    void loginUser_Success() {
        when(userRepository.findByEmail(loginRequest.getEmail()))
                .thenReturn(Optional.of(mockUser));
        when(encoder.matches(loginRequest.getPassword(), mockUser.getPassword()))
                .thenReturn(true);
        when(jwtUtils.generateToken(anyString(), anyString(), anyLong()))
                .thenReturn("accessToken");
        when(jwtUtils.generateRefreshToken())  // no argument now
                .thenReturn("refreshToken");
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenReturn(new RefreshToken());

        AuthResponse response = authService.loginUser(loginRequest);

        assertNotNull(response);
        assertEquals("accessToken", response.getToken());
        assertEquals("refreshToken", response.getRefreshToken());
        assertEquals(Role.CUSTOMER, response.getRole());
        assertEquals("Login successful!", response.getMessage());
    }

    @Test
    void loginUser_UserNotFound_ThrowsException() {
        when(userRepository.findByEmail(loginRequest.getEmail()))
                .thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> authService.loginUser(loginRequest));
    }

    @Test
    void loginUser_InvalidPassword_ThrowsException() {
        when(userRepository.findByEmail(loginRequest.getEmail()))
                .thenReturn(Optional.of(mockUser));
        when(encoder.matches(loginRequest.getPassword(), mockUser.getPassword()))
                .thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.loginUser(loginRequest));
    }

    // ==================== LOGOUT TESTS ====================

    @Test
    void logout_Success() {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("validToken");
        refreshToken.setRevoked(false);

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("validToken");

        when(refreshTokenRepository.findByToken("validToken"))
                .thenReturn(Optional.of(refreshToken));
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenReturn(refreshToken);

        String result = authService.logout(request);

        assertEquals("Logged out successfully!", result);
        assertTrue(refreshToken.isRevoked());
    }

    @Test
    void logout_InvalidToken_ThrowsException() {
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("invalidToken");

        when(refreshTokenRepository.findByToken("invalidToken"))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> authService.logout(request));
    }

    // ==================== GET USER BY ID TESTS ====================

    @Test
    void getUserById_Success() {
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(mockUser));

        UserResponse response = authService.getUserById(1L);

        assertNotNull(response);
        assertEquals(1L, response.getUserId());
        assertEquals("Test User", response.getName());
        assertEquals("test@gmail.com", response.getEmail());
        assertEquals(Role.CUSTOMER, response.getRole());
    }

    @Test
    void getUserById_NotFound_ThrowsException() {
        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> authService.getUserById(99L));
    }

    // ==================== FORGOT PASSWORD TESTS ====================

    @Test
    void forgotPassword_UserNotFound_ThrowsException() {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("notfound@gmail.com");

        when(userRepository.findByEmail("notfound@gmail.com"))
                .thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> authService.forgotPassword(request));
    }

    // ==================== REFRESH TOKEN TESTS ====================

    @Test
    void refreshToken_InvalidToken_ThrowsException() {
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("invalidToken");

        when(refreshTokenRepository.findByToken("invalidToken"))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> authService.refreshToken(request));
    }

    @Test
    void refreshToken_RevokedToken_ThrowsException() {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("revokedToken");
        refreshToken.setRevoked(true);

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("revokedToken");

        when(refreshTokenRepository.findByToken("revokedToken"))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(RuntimeException.class,
                () -> authService.refreshToken(request));
    }

    @Test
    void refreshToken_ExpiredToken_ThrowsException() {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("expiredToken");
        refreshToken.setRevoked(false);
        refreshToken.setExpiresAt(LocalDateTime.now().minusDays(1));

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("expiredToken");

        when(refreshTokenRepository.findByToken("expiredToken"))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(RuntimeException.class,
                () -> authService.refreshToken(request));
    }
}