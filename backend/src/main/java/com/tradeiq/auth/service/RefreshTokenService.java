package com.tradeiq.auth.service;

import com.tradeiq.auth.entity.RefreshToken;
import com.tradeiq.auth.repository.RefreshTokenRepository;
import com.tradeiq.common.config.AppSecurityProperties;
import com.tradeiq.common.exception.UnauthorizedException;
import com.tradeiq.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final AppSecurityProperties securityProperties;

    @Transactional
    public String issueRefreshToken(User user) {
        String rawToken = generateOpaqueToken();
        String tokenHash = sha256Hex(rawToken);
        Instant expiresAt = Instant.now().plusMillis(securityProperties.getJwt().getRefreshTokenExpirationMs());

        refreshTokenRepository.save(new RefreshToken(user, tokenHash, expiresAt));
        return rawToken;
    }

    @Transactional
    public RotationResult rotateRefreshToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Refresh token is missing");
        }

        String tokenHash = sha256Hex(rawToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        Instant now = Instant.now();
        if (!existing.isActive(now)) {
            // Revoke all active tokens for this user if a revoked token is replayed
            if (existing.getRevokedAt() != null) {
                refreshTokenRepository.revokeAllActiveByUserId(existing.getUser().getId(), now);
            }
            throw new UnauthorizedException("Refresh token is expired or revoked");
        }

        existing.setRevokedAt(now);
        refreshTokenRepository.save(existing);

        User user = existing.getUser();
        if (!user.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        String newRawToken = issueRefreshToken(user);
        return new RotationResult(user, newRawToken);
    }

    @Transactional
    public void revokeToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        String tokenHash = sha256Hex(rawToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    public record RotationResult(User user, String rawRefreshToken) {
    }
}
