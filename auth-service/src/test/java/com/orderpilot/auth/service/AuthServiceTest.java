package com.orderpilot.auth.service;

import com.orderpilot.auth.api.LoginRequest;
import com.orderpilot.auth.api.RegisterRequest;
import com.orderpilot.auth.api.TokenResponse;
import com.orderpilot.auth.api.UserResponse;
import com.orderpilot.auth.security.JwtService;
import com.orderpilot.auth.user.Role;
import com.orderpilot.auth.user.User;
import com.orderpilot.auth.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private LoginAttemptService loginAttemptService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        loginAttemptService = mock(LoginAttemptService.class);
        authService = new AuthService(userRepository, passwordEncoder, jwtService, loginAttemptService);
    }

    @Test
    void registerNormalizesInputAndCreatesCustomer() {
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(
                new RegisterRequest("  Ada@Example.COM ", "password123", "  Ada Lovelace "));

        assertEquals("ada@example.com", response.email());
        assertEquals("Ada Lovelace", response.fullName());
        assertEquals(Role.CUSTOMER, response.role());
        assertNotNull(response.id());
        assertNotNull(response.createdAt());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertEquals("hashed-password", captor.getValue().getPasswordHash());
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.register(new RegisterRequest("Ada@example.com", "password123", "Ada")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Email is already registered", ex.getReason());
        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void registerMapsConcurrentDuplicateToConflict() {
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("unique violation"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.register(new RegisterRequest("ada@example.com", "password123", "Ada")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Email is already registered", ex.getReason());
    }

    @Test
    void loginReturnsTokenAndUserForValidCredentials() {
        User user = new User("ada@example.com", "hashed-password", "Ada Lovelace", Role.ADMIN);
        Instant expiresAt = Instant.now().plusSeconds(3600);
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed-password")).thenReturn(true);
        when(jwtService.issue(user)).thenReturn(new JwtService.IssuedToken("signed-jwt", expiresAt));

        TokenResponse response = authService.login(new LoginRequest("  ADA@EXAMPLE.COM ", "password123"));

        assertEquals("signed-jwt", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(expiresAt, response.expiresAt());
        assertEquals(user.getId(), response.user().id());
        assertEquals("ada@example.com", response.user().email());
        assertEquals(Role.ADMIN, response.user().role());
        verify(loginAttemptService).isLocked("ada@example.com");
        verify(loginAttemptService).clearFailures("ada@example.com");
    }

    @Test
    void loginRejectsLockedAccountWithoutCheckingPasswordOrIssuingToken() {
        when(loginAttemptService.isLocked("ada@example.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("ada@example.com", "password123")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("Too many failed login attempts. Please try again later.", ex.getReason());
        verify(userRepository, never()).findByEmail(anyString());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(loginAttemptService, never()).recordFailure(anyString());
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginRejectsUnknownEmailWithoutCheckingPasswordOrIssuingToken() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("nobody@example.com", "password123")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("Invalid email or password", ex.getReason());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(loginAttemptService).recordFailure("nobody@example.com");
        verify(loginAttemptService, never()).clearFailures(anyString());
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginRejectsWrongPasswordAndRecordsFailure() {
        User user = new User("ada@example.com", "hashed-password", "Ada Lovelace", Role.CUSTOMER);
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("ada@example.com", "wrong-password")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("Invalid email or password", ex.getReason());
        verify(loginAttemptService).recordFailure("ada@example.com");
        verify(loginAttemptService, never()).clearFailures(anyString());
        verifyNoInteractions(jwtService);
    }

    @Test
    void getProfileReturnsMappedUser() {
        User user = new User("ada@example.com", "hashed", "Ada Lovelace", Role.CUSTOMER);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UserResponse response = authService.getProfile(user.getId());

        assertEquals(user.getId(), response.id());
        assertEquals("ada@example.com", response.email());
        assertEquals("Ada Lovelace", response.fullName());
        assertEquals(Role.CUSTOMER, response.role());
    }

    @Test
    void getProfileRejectsMissingUser() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.getProfile(userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("User not found", ex.getReason());
    }
}
