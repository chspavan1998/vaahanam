package com.vaahanam.providers.rapido;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaahanam.platform.exception.BadRequestException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts Rapido session fields from a DevTools "Copy as cURL" command.
 */
public final class RapidoCurlParser {

    private static final Pattern HEADER_PATTERN = Pattern.compile(
            "-H\\s+(?:'([^']*)'|\"([^\"]*)\")",
            Pattern.CASE_INSENSITIVE
    );

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private RapidoCurlParser() {
    }

    public record ParsedSession(
            String accessToken,
            String rapidoUserId,
            Map<String, String> sessionHeaders
    ) {
    }

    public static ParsedSession parse(String curl) {
        if (curl == null || curl.isBlank()) {
            throw new BadRequestException("cURL command is required");
        }

        String normalized = curl.replace("\\\r\n", " ").replace("\\\n", " ").replace("\r\n", " ");
        Map<String, String> headers = new HashMap<>();
        Matcher matcher = HEADER_PATTERN.matcher(normalized);
        while (matcher.find()) {
            String header = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (header == null || !header.contains(":")) {
                continue;
            }
            int colon = header.indexOf(':');
            String name = header.substring(0, colon).trim().toLowerCase();
            String value = header.substring(colon + 1).trim();
            headers.put(name, value);
        }

        String authorization = headers.get("authorization");
        if (authorization == null || authorization.isBlank()) {
            throw new BadRequestException("No authorization header found in cURL");
        }

        String accessToken = authorization.startsWith("Bearer ")
                ? authorization.substring("Bearer ".length()).trim()
                : authorization.trim();
        if (accessToken.isBlank() || "Bearer".equalsIgnoreCase(accessToken)) {
            throw new BadRequestException("Rapido Bearer token missing in cURL authorization header");
        }

        Map<String, String> sessionHeaders = new HashMap<>();
        copyHeader(headers, sessionHeaders, "x-m");
        copyHeader(headers, sessionHeaders, "x-pm");
        copyHeader(headers, sessionHeaders, "x-km");
        copyHeader(headers, sessionHeaders, "x-ekref");

        String rapidoUserId = extractUserId(headers, accessToken);
        if (rapidoUserId == null || rapidoUserId.isBlank()) {
            throw new BadRequestException("Could not determine Rapido user id from cURL (x-consumer-username, user, or JWT)");
        }

        return new ParsedSession(accessToken, rapidoUserId, sessionHeaders);
    }

    private static void copyHeader(Map<String, String> from, Map<String, String> to, String name) {
        String value = from.get(name);
        if (value != null && !value.isBlank()) {
            to.put(name, value);
        }
    }

    private static String extractUserId(Map<String, String> headers, String accessToken) {
        String consumer = headers.get("x-consumer-username");
        if (consumer != null && !consumer.isBlank()) {
            return consumer.replace(":", "").trim();
        }

        String userHeader = headers.get("user");
        if (userHeader != null && !userHeader.isBlank()) {
            try {
                JsonNode node = MAPPER.readTree(userHeader);
                if (node.has("_id")) {
                    return node.get("_id").asText();
                }
                if (node.has("userId")) {
                    return node.get("userId").asText();
                }
            } catch (Exception ignored) {
                // fall through to JWT decode
            }
        }

        return userIdFromJwt(accessToken);
    }

    static String userIdFromJwt(String jwt) {
        try {
            String[] parts = jwt.split("\\.");
            if (parts.length < 2) {
                return null;
            }
            byte[] payload = Base64.getUrlDecoder().decode(padBase64(parts[1]));
            JsonNode node = MAPPER.readTree(new String(payload, StandardCharsets.UTF_8));
            if (node.has("_id")) {
                return node.get("_id").asText();
            }
            if (node.has("userId")) {
                return node.get("userId").asText();
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private static String padBase64(String value) {
        int mod = value.length() % 4;
        if (mod == 0) {
            return value;
        }
        return value + "=".repeat(4 - mod);
    }
}
