package com.tradeiq.auth;

import com.tradeiq.auth.dto.AuthResponse;
import com.tradeiq.auth.dto.LoginRequest;
import com.tradeiq.auth.dto.RegisterRequest;
import com.tradeiq.auth.service.AuthService;
import com.tradeiq.auth.service.RefreshTokenService;
import com.tradeiq.common.exception.ConflictException;
import com.tradeiq.common.security.JwtService;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerCreatesUserAndIssuesTokens() {
        RegisterRequest request = new RegisterRequest("Shantanu", "Shantanu@Example.com", "StrongPass123");
        User saved = new User("Shantanu", "shantanu@example.com", "hashed");
        saved.setId(1L);

        when(userRepository.existsByEmailIgnoreCase("shantanu@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(saved);
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("access-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.issueRefreshToken(saved)).thenReturn("refresh-raw");

        AuthService.AuthResult result = authService.register(request);

        AuthResponse response = result.response();
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().email()).isEqualTo("shantanu@example.com");
        assertThat(result.refreshToken()).isEqualTo("refresh-raw");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Shantanu", "user@example.com", "StrongPass123");
        when(userRepository.existsByEmailIgnoreCase("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginRejectsInvalidCredentials() {
        LoginRequest request = new LoginRequest("user@example.com", "WrongPass");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void loginIssuesTokensForValidCredentials() {
        LoginRequest request = new LoginRequest("user@example.com", "StrongPass123");
        User user = new User("Shantanu", "user@example.com", "hashed");
        user.setId(1L);
        UserPrincipal principal = new UserPrincipal(user);
        Authentication auth = mock(Authentication.class);

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(principal);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(any())).thenReturn("access-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.issueRefreshToken(user)).thenReturn("refresh-raw");

        AuthService.AuthResult result = authService.login(request);

        assertThat(result.response().accessToken()).isEqualTo("access-jwt");
        assertThat(result.refreshToken()).isEqualTo("refresh-raw");
    }

    @Test
    void googleLoginCreatesAccountAndIssuesTokens() {
        User saved = new User("Shantanu", "shantanu@example.com", "hashed");
        saved.setId(2L);

        when(userRepository.findByEmailIgnoreCase("shantanu@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(saved);
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("google-access-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.issueRefreshToken(saved)).thenReturn("google-refresh-raw");

        AuthService.AuthResult result = authService.loginWithGoogle("Shantanu", "Shantanu@Example.com");

        assertThat(result.response().accessToken()).isEqualTo("google-access-jwt");
        assertThat(result.response().user().email()).isEqualTo("shantanu@example.com");
        assertThat(result.refreshToken()).isEqualTo("google-refresh-raw");
        verify(userRepository).save(any(User.class));
    }
}
