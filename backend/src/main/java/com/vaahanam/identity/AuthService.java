package com.vaahanam.identity;

import com.vaahanam.identity.dto.AuthResponse;
import com.vaahanam.identity.dto.LoginRequest;
import com.vaahanam.identity.dto.RefreshRequest;
import com.vaahanam.identity.dto.RegisterRequest;
import com.vaahanam.platform.exception.BadRequestException;
import com.vaahanam.platform.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByPhone(request.phone())) {
            throw new BadRequestException("Phone number already registered");
        }

        User user = User.builder()
                .phone(request.phone())
                .email(request.email())
                .displayName(request.displayName())
                .passwordHash(passwordEncoder.encode(request.password()))
                .build();

        userRepository.save(user);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.phone(), request.password())
        );

        User user = userRepository.findByPhone(request.phone())
                .orElseThrow(() -> new BadRequestException("User not found"));

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String subject = jwtService.extractSubject(request.refreshToken());
        String tokenHash = hashToken(request.refreshToken());

        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (stored.getExpiresAt().isBefore(Instant.now())) {
            refreshTokenRepository.delete(stored);
            throw new BadRequestException("Refresh token expired");
        }

        if (!jwtService.isTokenValid(request.refreshToken(), subject)) {
            throw new BadRequestException("Invalid refresh token");
        }

        refreshTokenRepository.delete(stored);
        return issueTokens(stored.getUser());
    }

    private AuthResponse issueTokens(User user) {
        refreshTokenRepository.deleteByUserId(user.getId());

        String accessToken = jwtService.generateAccessToken(user.getPhone(), Map.of(
                "userId", user.getId().toString(),
                "displayName", user.getDisplayName()
        ));
        String refreshToken = jwtService.generateRefreshToken(user.getPhone());

        RefreshToken refreshEntity = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(refreshToken))
                .expiresAt(Instant.now().plusSeconds(7L * 24 * 60 * 60))
                .build();
        refreshTokenRepository.save(refreshEntity);

        return new AuthResponse(
                user.getId(),
                user.getPhone(),
                user.getDisplayName(),
                accessToken,
                refreshToken,
                "Bearer"
        );
    }

    private static String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
