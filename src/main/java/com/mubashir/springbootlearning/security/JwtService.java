
package com.mubashir.springbootlearning.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Collection;
import java.util.List;

@Service
public class JwtService {

    private final SecretKey key;

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(secret)
        );
    }

    public String generateExpiredToken(String email) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .subject(email)
                .claim("token_type", "user")
                .issuedAt(new Date(now - 120_000))
                .expiration(new Date(now - 60_000))
                .signWith(key)
                .compact();
    }

    public String generateToken(String email) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .subject(email)
                .claim("token_type", "user")
                .issuedAt(new Date(now))
                .expiration(new Date(now + 60 * 60 * 1000L))
                .signWith(key)
                .compact();
    }

    public String generateClientToken(String clientId) {
        return generateClientToken(clientId, List.of());
    }

    public String generateClientToken(String clientId, Collection<String> scopes) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .subject(clientId)
                .claim("token_type", "client")
                .claim("scopes", scopes)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 15 * 60 * 1000L))
                .signWith(key)
                .compact();
    }

    public String extractClientId(String token) {
        Claims claims = extractClaims(token);
        if (!"client".equals(claims.get("token_type", String.class))) {
            throw new IllegalArgumentException("Not a client access token");
        }
        return claims.getSubject();
    }

    public List<String> extractScopes(String token) {
        Object value = extractClaims(token).get("scopes");
        if (!(value instanceof Collection<?> values)) return List.of();
        return values.stream().filter(String.class::isInstance).map(String.class::cast).toList();
    }

    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractEmail(String token) {
        Claims claims = extractClaims(token);

        if (!"user".equals(claims.get("token_type", String.class))) {
            throw new IllegalArgumentException("Not a user access token");
        }

        return claims.getSubject();
    }

    public boolean isTokenValid(String token, String email) {
        return extractEmail(token).equals(email);
    }
}
