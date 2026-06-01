package com.vaahanam.providers.rapido;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaahanam.identity.User;
import com.vaahanam.identity.UserRepository;
import com.vaahanam.platform.exception.BadRequestException;
import com.vaahanam.platform.security.SecurityUtils;
import com.vaahanam.platform.security.TokenEncryptionService;
import com.vaahanam.providers.core.ProviderToken;
import com.vaahanam.providers.core.ProviderTokenRepository;
import com.vaahanam.providers.rapido.dto.RapidoLinkFromCurlRequest;
import com.vaahanam.providers.rapido.dto.RapidoLinkRequest;
import com.vaahanam.providers.rapido.dto.RapidoLinkStatusResponse;
import com.vaahanam.providers.rapido.dto.RapidoOtpVerifyRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RapidoLinkService {

    private static final String PROVIDER_CODE = "RAPIDO";

    private final ProviderTokenRepository providerTokenRepository;
    private final UserRepository userRepository;
    private final TokenEncryptionService tokenEncryptionService;
    private final SecurityUtils securityUtils;
    private final RapidoApiClient rapidoApiClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Transactional
    public RapidoLinkStatusResponse link(RapidoLinkRequest request) {
        return saveSession(
                request.accessToken(),
                request.rapidoUserId(),
                request.sessionHeaders()
        );
    }

    @Transactional
    public RapidoLinkStatusResponse linkFromCurl(RapidoLinkFromCurlRequest request) {
        RapidoCurlParser.ParsedSession parsed = RapidoCurlParser.parse(request.curl());
        return saveSession(parsed.accessToken(), parsed.rapidoUserId(), parsed.sessionHeaders());
    }

    @Transactional
    public RapidoLinkStatusResponse linkFromOtp(RapidoOtpVerifyRequest request) {
        RapidoApiClient.RapidoAuthResult auth = rapidoApiClient.verifyOtp(request.mobile(), request.otp());
        RapidoLinkStatusResponse status = saveSession(auth.accessToken(), auth.rapidoUserId(), Map.of());
        if (!status.hasSessionHeaders()) {
            return new RapidoLinkStatusResponse(
                    status.linked(),
                    status.rapidoUserId(),
                    status.expiresAt(),
                    false,
                    "OTP linked JWT saved. For live fares, also call POST /link/curl with a getFareEstimate cURL from DevTools."
            );
        }
        return status;
    }

    private RapidoLinkStatusResponse saveSession(
            String accessToken,
            String rapidoUserId,
            Map<String, String> sessionHeaders
    ) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BadRequestException("Rapido access token is required");
        }
        if (rapidoUserId == null || rapidoUserId.isBlank()) {
            throw new BadRequestException("Rapido user id is required");
        }

        User user = userRepository.findById(securityUtils.currentUserId())
                .orElseThrow(() -> new BadRequestException("User not found"));

        String sessionEnc = null;
        if (sessionHeaders != null && !sessionHeaders.isEmpty()) {
            try {
                sessionEnc = tokenEncryptionService.encrypt(
                        objectMapper.writeValueAsString(sessionHeaders)
                );
            } catch (Exception ex) {
                throw new BadRequestException("Invalid session headers payload");
            }
        }

        ProviderToken token = providerTokenRepository
                .findByUserIdAndProviderCode(user.getId(), PROVIDER_CODE)
                .orElse(ProviderToken.builder().user(user).providerCode(PROVIDER_CODE).build());

        token.setExternalUserId(rapidoUserId);
        token.setAccessTokenEnc(tokenEncryptionService.encrypt(accessToken));
        if (sessionEnc != null) {
            token.setSessionHeadersEnc(sessionEnc);
        }
        token.setExpiresAt(Instant.now().plusSeconds(7L * 24 * 60 * 60));
        providerTokenRepository.save(token);

        return status();
    }

    @Transactional(readOnly = true)
    public RapidoLinkStatusResponse status() {
        return providerTokenRepository.findByUserIdAndProviderCode(securityUtils.currentUserId(), PROVIDER_CODE)
                .map(this::toStatus)
                .orElse(new RapidoLinkStatusResponse(
                        false,
                        null,
                        null,
                        false,
                        "Rapido not linked"
                ));
    }

    private RapidoLinkStatusResponse toStatus(ProviderToken token) {
        boolean hasHeaders = token.getSessionHeadersEnc() != null && !token.getSessionHeadersEnc().isBlank();
        String message = hasHeaders
                ? "Rapido linked with live-fare session headers"
                : "Rapido JWT linked but x-m/x-pm headers missing — paste a getFareEstimate cURL via POST /link/curl";
        return new RapidoLinkStatusResponse(
                true,
                token.getExternalUserId(),
                token.getExpiresAt(),
                hasHeaders,
                message
        );
    }

    @Transactional
    public void unlink() {
        providerTokenRepository.findByUserIdAndProviderCode(securityUtils.currentUserId(), PROVIDER_CODE)
                .ifPresent(providerTokenRepository::delete);
    }

    public Optional<LinkedRapidoSession> sessionForUser(java.util.UUID userId) {
        return providerTokenRepository.findByUserIdAndProviderCode(userId, PROVIDER_CODE)
                .filter(t -> t.getExpiresAt() == null || t.getExpiresAt().isAfter(Instant.now()))
                .map(this::toSession);
    }

    private LinkedRapidoSession toSession(ProviderToken token) {
        String accessToken = tokenEncryptionService.decrypt(token.getAccessTokenEnc());
        Map<String, String> headers = Map.of();
        if (token.getSessionHeadersEnc() != null) {
            try {
                headers = objectMapper.readValue(
                        tokenEncryptionService.decrypt(token.getSessionHeadersEnc()),
                        new TypeReference<>() {
                        }
                );
            } catch (Exception ignored) {
                headers = Map.of();
            }
        }
        return new LinkedRapidoSession(token.getExternalUserId(), accessToken, headers);
    }

    public record LinkedRapidoSession(String rapidoUserId, String accessToken, Map<String, String> sessionHeaders) {
    }
}
