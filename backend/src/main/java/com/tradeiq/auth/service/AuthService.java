package com.tradeiq.auth.service;

import com.tradeiq.auth.dto.AuthResponse;
import com.tradeiq.auth.dto.LoginRequest;
import com.tradeiq.auth.dto.RegisterRequest;
import com.tradeiq.common.exception.ConflictException;
import com.tradeiq.common.exception.UnauthorizedException;
import com.tradeiq.common.security.JwtService;
import com.tradeiq.common.security.UserPrincipal;
import com.tradeiq.user.dto.UserResponse;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public AuthResult register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password())
        );
        User saved = userRepository.save(user);

        return issueTokensForUser(saved);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow();

        return issueTokensForUser(user);
    }

    @Transactional
    public AuthResult loginWithGoogle(String name, String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseGet(() -> {
                    String accountName = name == null || name.isBlank()
                            ? normalizedEmail.substring(0, normalizedEmail.indexOf('@'))
                            : name.trim();
                    if (accountName.length() > 120) {
                        accountName = accountName.substring(0, 120);
                    }
                    return userRepository.save(new User(
                            accountName,
                            normalizedEmail,
                            passwordEncoder.encode(UUID.randomUUID().toString())
                    ));
                });

        if (!user.isEnabled()) {
            throw new UnauthorizedException("This account is disabled");
        }

        return issueTokensForUser(user);
    }

    @Transactional
    public AuthResult refresh(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotated = refreshTokenService.rotateRefreshToken(rawRefreshToken);
        User user = rotated.user();
        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);

        AuthResponse response = AuthResponse.bearer(
                accessToken,
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
        return new AuthResult(response, rotated.rawRefreshToken());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeToken(rawRefreshToken);
    }

    private AuthResult issueTokensForUser(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String refreshToken = refreshTokenService.issueRefreshToken(user);

        AuthResponse response = AuthResponse.bearer(
                accessToken,
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
        return new AuthResult(response, refreshToken);
    }

    public record AuthResult(AuthResponse response, String refreshToken) {
    }
}
