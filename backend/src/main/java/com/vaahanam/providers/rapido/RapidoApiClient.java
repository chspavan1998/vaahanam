package com.vaahanam.providers.rapido;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaahanam.platform.config.RapidoProperties;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.rapido.dto.RapidoFareEstimateResponse;
import com.vaahanam.platform.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RapidoApiClient {

    private final RapidoProperties rapidoProperties;
    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RapidoAuthResult verifyOtp(String mobile, String otp) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "mobileNumber", mobile,
                    "otp", otp
            ));

            String responseBody = restClient.post()
                    .uri(rapidoProperties.baseUrl() + "/pwa/api/auth/verifyOtp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("appid", rapidoProperties.appId())
                    .header("appversion", rapidoProperties.appVersion())
                    .header("channel-name", "pwa")
                    .header("channel-entity", "customer")
                    .header("channel-host", "browser")
                    .header("authorization", "Bearer")
                    .body(body)
                    .retrieve()
                    .body(String.class);

            return parseAuthResponse(responseBody);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Rapido verifyOtp failed: {}", ex.getMessage());
            throw new BadRequestException("Rapido OTP verification failed: " + ex.getMessage());
        }
    }

    public Optional<RapidoFareEstimateResponse> getFareEstimate(
            String accessToken,
            String rapidoUserId,
            Map<String, String> sessionHeaders,
            GeoPoint pickup,
            GeoPoint drop,
            String pickupLabel,
            String dropLabel
    ) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "pickupLocation", location(pickup, pickupLabel),
                    "dropLocation", location(drop, dropLabel),
                    "paymentType", "cash",
                    "couponCode", "",
                    "customer", rapidoUserId
            ));

            RestClient.RequestBodySpec request = restClient.post()
                    .uri(rapidoProperties.baseUrl() + "/pwa/api/pricing/getFareEstimate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("appid", rapidoProperties.appId())
                    .header("appversion", rapidoProperties.appVersion())
                    .header("channel-name", "pwa")
                    .header("channel-entity", "customer")
                    .header("channel-host", "browser")
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Referer", rapidoProperties.baseUrl() + "/home")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("authorization", "Bearer " + accessToken)
                    .header("x-consumer-username", rapidoUserId + ":")
                    .header("user", "{\"_id\":\"" + rapidoUserId + "\"}")
                    .header("latitude", String.format(Locale.US, "%f", drop.lat()))
                    .header("longitude", String.format(Locale.US, "%f", drop.lng()));

            if (sessionHeaders != null) {
                putIfPresent(request, "x-m", sessionHeaders.get("x-m"));
                putIfPresent(request, "x-pm", sessionHeaders.get("x-pm"));
                putIfPresent(request, "x-km", sessionHeaders.get("x-km"));
                putIfPresent(request, "x-ekref", sessionHeaders.get("x-ekref"));
            }

            String responseBody = request.body(body).retrieve().body(String.class);
            RapidoFareEstimateResponse parsed = parseFareResponse(responseBody);
            if (parsed.services().isEmpty()) {
                log.warn("Rapido fare estimate returned no services. Body prefix: {}",
                        responseBody != null && responseBody.length() > 400
                                ? responseBody.substring(0, 400) + "..."
                                : responseBody);
                return Optional.empty();
            }
            return Optional.of(parsed);
        } catch (Exception ex) {
            log.warn("Rapido fare estimate failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private static void putIfPresent(RestClient.RequestBodySpec request, String name, String value) {
        if (value != null && !value.isBlank()) {
            request.header(name, value);
        }
    }

    private RapidoAuthResult parseAuthResponse(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        String token = firstText(root, "token", "accessToken", "jwt");
        if (token == null && root.has("data")) {
            token = firstText(root.path("data"), "token", "accessToken", "jwt");
        }
        if (token == null || token.isBlank()) {
            String message = firstText(root, "message", "error", "status");
            throw new BadRequestException(
                    message != null ? message : "Rapido did not return an access token"
            );
        }

        String userId = RapidoCurlParser.userIdFromJwt(token);
        if (userId == null && root.has("data")) {
            userId = firstText(root.path("data"), "_id", "userId", "id");
        }
        if (userId == null) {
            userId = firstText(root, "_id", "userId", "id");
        }
        if (userId == null || userId.isBlank()) {
            throw new BadRequestException("Rapido token received but user id could not be parsed");
        }

        return new RapidoAuthResult(userId, token);
    }

    public record RapidoAuthResult(String rapidoUserId, String accessToken) {
    }

    private static Map<String, Object> location(GeoPoint point, String label) {
        String name = label != null ? label : "Location";
        return Map.of(
                "lat", point.lat(),
                "lng", point.lng(),
                "displayName", name,
                "address", name
        );
    }

    private RapidoFareEstimateResponse parseFareResponse(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        List<RapidoFareEstimateResponse.ServiceFare> services = new ArrayList<>();

        JsonNode quotes = root.path("data").path("quotes");
        if (quotes.isMissingNode()) {
            quotes = root.path("quotes");
        }
        if (quotes.isMissingNode()) {
            quotes = root.path("data").path("services");
        }
        if (quotes.isMissingNode()) {
            quotes = root.path("data").path("fareEstimates");
        }
        if (quotes.isMissingNode() && root.path("data").isObject()) {
            quotes = root.path("data").path("estimate").path("quotes");
        }

        if (quotes.isArray()) {
            for (JsonNode quote : quotes) {
                String type = firstText(quote, "serviceType", "type", "name", "serviceName");
                String display = firstText(quote, "displayName", "name", "serviceName");
                BigDecimal amount = firstAmount(quote);
                int eta = firstInt(quote, "eta", "etaInMin", "duration");
                if (amount != null) {
                    services.add(new RapidoFareEstimateResponse.ServiceFare(
                            type != null ? type : "RIDE",
                            display != null ? display : type,
                            amount,
                            eta,
                            true
                    ));
                }
            }
        }

        if (services.isEmpty() && root.has("amount")) {
            services.add(new RapidoFareEstimateResponse.ServiceFare(
                    "RIDE",
                    "Rapido",
                    new BigDecimal(root.path("amount").asText("0")),
                    root.path("eta").asInt(0),
                    true
            ));
        }

        return new RapidoFareEstimateResponse(services, root.path("status").asText("ok"));
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.has(field) && !node.get(field).isNull()) {
                return node.get(field).asText();
            }
        }
        return null;
    }

    private static int firstInt(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.has(field) && !node.get(field).isNull()) {
                return node.get(field).asInt();
            }
        }
        return 0;
    }

    private static BigDecimal firstAmount(JsonNode node) {
        for (String field : new String[]{"amount", "fare", "price", "finalFare", "estimatedFare"}) {
            if (node.has(field) && !node.get(field).isNull()) {
                return new BigDecimal(node.get(field).asText());
            }
        }
        JsonNode fareObj = node.path("fare");
        if (fareObj.has("amount")) {
            return new BigDecimal(fareObj.path("amount").asText());
        }
        return null;
    }
}
