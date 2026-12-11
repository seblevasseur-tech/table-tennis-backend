package com.tabletennisbusiness.app.infrastructure.adapter.out.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.port.out.AuthTokenPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class HmacJwtTokenAdapter implements AuthTokenPort {

    private static final long TTL_SECONDS = 7L * 24 * 3600; // 7 days
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final byte[] secretBytes;
    private final ObjectMapper objectMapper;

    public HmacJwtTokenAdapter(
            @Value("${app.auth.jwt-secret:pingmatch-dev-secret-change-in-prod-32bytes-minimum}") String secret,
            ObjectMapper objectMapper
    ) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    @Override
    public String issueToken(UserAccount account) {
        try {
            long now = Instant.now().getEpochSecond();
            String header = URL_ENCODER.encodeToString(
                    objectMapper.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
            String payload = URL_ENCODER.encodeToString(
                    objectMapper.writeValueAsBytes(Map.of(
                            "sub", account.id().value().toString(),
                            "usr", account.username(),
                            "iat", now,
                            "exp", now + TTL_SECONDS
                    )));
            String signingInput = header + "." + payload;
            String signature = URL_ENCODER.encodeToString(hmacSha256(signingInput));
            return signingInput + "." + signature;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to issue auth token", e);
        }
    }

    @Override
    public Optional<UserId> verifyAndExtractUserId(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) return Optional.empty();
        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] providedSig = URL_DECODER.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, providedSig)) {
                return Optional.empty();
            }
            JsonNode payload = objectMapper.readTree(URL_DECODER.decode(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (Instant.now().getEpochSecond() > exp) {
                return Optional.empty();
            }
            String sub = payload.path("sub").asText(null);
            if (sub == null) return Optional.empty();
            return Optional.of(UserId.of(UUID.fromString(sub)));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private byte[] hmacSha256(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }
}
