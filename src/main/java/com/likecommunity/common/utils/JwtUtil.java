package com.likecommunity.common.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * JWT工具类 — Access Token + Refresh Token 双Token机制
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.access-token-ttl}")
    private long accessTokenTtl;

    @Value("${jwt.refresh-token-ttl}")
    private long refreshTokenTtl;

    public String generateAccessToken(Long userId, String phone) {
        return JWT.create()
                .withSubject(String.valueOf(userId))
                .withClaim("phone", phone)
                .withClaim("type", "access")
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + accessTokenTtl))
                .sign(Algorithm.HMAC256(secret));
    }

    public String generateRefreshToken(Long userId, String phone) {
        return JWT.create()
                .withSubject(String.valueOf(userId))
                .withClaim("phone", phone)
                .withClaim("type", "refresh")
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + refreshTokenTtl))
                .sign(Algorithm.HMAC256(secret));
    }

    public DecodedJWT verifyAndDecode(String token) {
        try {
            JWTVerifier verifier = JWT.require(Algorithm.HMAC256(secret)).build();
            return verifier.verify(token);
        } catch (JWTVerificationException e) {
            log.warn("JWT验证失败: {}", e.getMessage());
            return null;
        }
    }

    public Long getUserId(String token) {
        DecodedJWT jwt = verifyAndDecode(token);
        if (jwt == null) return null;
        return Long.parseLong(jwt.getSubject());
    }

    public String getPhone(String token) {
        DecodedJWT jwt = verifyAndDecode(token);
        if (jwt == null) return null;
        return jwt.getClaim("phone").asString();
    }

    public boolean isAccessToken(String token) {
        DecodedJWT jwt = verifyAndDecode(token);
        if (jwt == null) return false;
        return "access".equals(jwt.getClaim("type").asString());
    }

    public boolean isExpired(String token) {
        DecodedJWT jwt = verifyAndDecode(token);
        if (jwt == null) return true;
        return jwt.getExpiresAt().before(new Date());
    }
}
