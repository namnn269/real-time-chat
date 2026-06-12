package com.namnn.myrealtimechat.auth;

import com.namnn.myrealtimechat.config.ChatProperties;
import com.namnn.myrealtimechat.user.UserEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class JwtService {
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final long expirationSeconds;

    public JwtService(JwtEncoder encoder, JwtDecoder decoder, ChatProperties properties) {
        this.encoder = encoder;
        this.decoder = decoder;
        this.expirationSeconds = properties.jwt().expirationSeconds();
    }

    public String createAccessToken(UserEntity user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("chat-service")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirationSeconds))
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
        )).getTokenValue();
    }

    public Long validateAndGetUserId(String token) {
        Jwt jwt = decoder.decode(token);
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("JWT subject must be a numeric user ID", exception);
        }
    }
}
