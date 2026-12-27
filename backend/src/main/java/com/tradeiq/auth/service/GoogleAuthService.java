package com.tradeiq.auth.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.tradeiq.auth.dto.GoogleLoginRequest;
import com.tradeiq.common.exception.ServiceUnavailableException;
import com.tradeiq.common.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    private final ObjectProvider<FirebaseAuth> firebaseAuthProvider;
    private final AuthService authService;

    public AuthService.AuthResult login(GoogleLoginRequest request) {
        FirebaseAuth firebaseAuth = firebaseAuthProvider.getIfAvailable();
        if (firebaseAuth == null) {
            throw new ServiceUnavailableException("Google sign-in is not configured");
        }

        FirebaseToken decodedToken;
        try {
            decodedToken = firebaseAuth.verifyIdToken(request.idToken());
        } catch (FirebaseAuthException exception) {
            throw new UnauthorizedException("Invalid or expired Google sign-in token");
        }

        Object firebaseClaim = decodedToken.getClaims().get("firebase");
        if (!(firebaseClaim instanceof Map<?, ?> claims)
                || !"google.com".equals(claims.get("sign_in_provider"))) {
            throw new UnauthorizedException("A Google sign-in token is required");
        }

        String email = decodedToken.getEmail();
        if (email == null || !email.contains("@") || !decodedToken.isEmailVerified()) {
            throw new UnauthorizedException("A verified Google email is required");
        }

        return authService.loginWithGoogle(decodedToken.getName(), email);
    }
}
