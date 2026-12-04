package com.codeinspector.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.codeinspector.config.SecurityProperties;
import com.codeinspector.entity.AppUser;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;

/**
 * Stateless JWT issuing and validation for the application's own
 * authentication. This is completely separate from GitHub authentication.
 *
 * The signing secret comes from the JWT_SECRET environment variable. When it
 * is not configured, an ephemeral random secret is generated and a warning is
 * logged: all sessions invalidate on restart. No secret is ever hardcoded.
 */
@Service
public class JwtTokenService {

        private static final Logger logger = LoggerFactory.getLogger(JwtTokenService.class);

        private final SecurityProperties properties;
        private SecretKey signingKey;

        public JwtTokenService(SecurityProperties properties) {
                this.properties = properties;
        }

        @PostConstruct
        void initializeKey() {
                String secret = properties.jwtSecret();
                if (secret == null || secret.isBlank()) {
                        byte[] randomKey = new byte[48];
                        new SecureRandom().nextBytes(randomKey);
                        signingKey = Keys.hmacShaKeyFor(randomKey);
                        logger.warn("JWT_SECRET is not configured; generated an ephemeral signing secret. "
                                        + "Tokens will be invalidated on every restart. Configure JWT_SECRET for stable sessions.");
                        return;
                }
                byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
                if (keyBytes.length < 32) {
                        throw new IllegalStateException(
                                        "JWT_SECRET must be at least 32 bytes long for HMAC-SHA256 signing.");
                }
                signingKey = Keys.hmacShaKeyFor(keyBytes);
        }

        public record TokenInfo(String token, int expiryHours) {
        }

        public TokenInfo issueToken(AppUser user) {
                Instant now = Instant.now();
                Instant expiry = now.plusSeconds(properties.jwtExpiryHours() * 3600L);
                String token = Jwts.builder()
                                .subject(user.getEmail())
                                .claim("uid", user.getId())
                                .claim("role", user.getRole().name())
                                .claim("mcp", user.isMustChangePassword())
                                .issuedAt(Date.from(now))
                                .expiration(Date.from(expiry))
                                .signWith(signingKey)
                                .compact();
                return new TokenInfo(token, properties.jwtExpiryHours());
        }

        /**
         * Validates the token and returns the verified claims. Returns null for
         * invalid or expired tokens.
         */
        public Claims parseToken(String token) {
                try {
                        return Jwts.parser()
                                        .verifyWith(signingKey)
                                        .build()
                                        .parseSignedClaims(token)
                                        .getPayload();
                } catch (JwtException | IllegalArgumentException exception) {
                        return null;
                }
        }
}
