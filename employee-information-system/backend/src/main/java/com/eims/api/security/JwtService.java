package com.eims.api.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Stateless HMAC-SHA256 JWT token issuer and verifier using standard Java cryptography.
 */
@Service
public class JwtService {
    private static final String HEADER = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] secretBytes;
    private final long expirationSeconds;

    public JwtService(
            @Value("${eis.security.jwt-secret}") String secret,
            @Value("${eis.security.jwt-expiration-minutes:480}") long expirationMinutes) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = Math.max(300, expirationMinutes * 60);
    }

    public String issueToken(String username, String role, Integer employeeId) {
        long now = Instant.now().getEpochSecond();
        long exp = now + expirationSeconds;
        String empPart = employeeId == null ? "null" : employeeId.toString();
        String payloadJson = "{\"sub\":\"" + escape(username) + "\",\"role\":\"" + escape(role)
                + "\",\"emp\":" + empPart + ",\"iat\":" + now + ",\"exp\":" + exp + "}";
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = HEADER + "." + payload;
        return signingInput + "." + sign(signingInput);
    }

    public Claims verify(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Missing token.");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed JWT.");
        }
        String expectedSig = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Invalid token signature.");
        }
        String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String sub = extractString(json, "sub");
        String role = extractString(json, "role");
        long exp = Long.parseLong(extractPrimitive(json, "exp"));
        if (Instant.now().getEpochSecond() > exp) {
            throw new IllegalArgumentException("Token expired.");
        }
        String empRaw = extractPrimitive(json, "emp");
        Integer empId = "null".equals(empRaw) ? null : Integer.valueOf(empRaw);
        return new Claims(sub, role, empId);
    }

    public record Claims(String username, String role, Integer employeeId) {
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("JWT signing failed", ex);
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String extractString(String json, String key) {
        String marker = "\"" + key + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) throw new IllegalArgumentException("Missing claim: " + key);
        int from = start + marker.length();
        int end = json.indexOf('"', from);
        return json.substring(from, end);
    }

    private static String extractPrimitive(String json, String key) {
        String marker = "\"" + key + "\":";
        int start = json.indexOf(marker);
        if (start < 0) throw new IllegalArgumentException("Missing claim: " + key);
        int from = start + marker.length();
        int end = from;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') {
            end++;
        }
        return json.substring(from, end).trim();
    }
}
