package com.college.reshub.security;

import com.college.reshub.common.BizException;
import com.college.reshub.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMinutes;

    public JwtUtil(AppProperties properties) {
        this.key = Keys.hmacShaKeyFor(properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
        this.expireMinutes = properties.getJwt().getExpireMinutes();
    }

    public String create(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.id()))
                .claim("username", user.username())
                .claim("realName", user.realName())
                .claim("role", user.role())
                .claim("specialtyId", user.specialtyId())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expireMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    public LoginUser parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
            Long id = Long.valueOf(claims.getSubject());
            Long specialtyId = claims.get("specialtyId") == null ? null : claims.get("specialtyId", Number.class).longValue();
            return new LoginUser(id,
                    claims.get("username", String.class),
                    claims.get("realName", String.class),
                    claims.get("role", String.class),
                    specialtyId);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(401, "登录状态无效，请重新登录");
        }
    }
}
