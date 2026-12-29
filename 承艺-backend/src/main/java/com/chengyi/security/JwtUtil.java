package com.chengyi.security;

import com.chengyi.common.BizException;
import com.chengyi.entity.User;
import com.chengyi.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JwtUtil —— JWT 签发、解析与当前账号状态校验。
 * 访问令牌与刷新令牌使用不同 tokenType，均绑定数据库 tokenVersion。
 */
@Component
public class JwtUtil {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String TYPE_CLAIM = "tokenType";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long expireMillis;
    private final long refreshExpireMillis;
    private final UserMapper userMapper;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expire-minutes:120}") long expireMinutes,
                   @Value("${jwt.refresh-expire-days:30}") long refreshExpireDays,
                   UserMapper userMapper) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireMinutes * 60_000L;
        this.refreshExpireMillis = refreshExpireDays * 24 * 60 * 60_000L;
        this.userMapper = userMapper;
    }

    /** 签发访问令牌；保留原方法名以兼容既有调用与测试。 */
    public String issue(Long userId, String role, long tokenVersion) {
        return issueToken(userId, role, tokenVersion, TYPE_ACCESS, expireMillis);
    }

    /** 签发仅可用于刷新访问令牌的长期令牌。 */
    public String issueRefresh(Long userId, String role, long tokenVersion) {
        return issueToken(userId, role, tokenVersion, TYPE_REFRESH, refreshExpireMillis);
    }

    private String issueToken(Long userId, String role, long tokenVersion,
                              String tokenType, long ttlMillis) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .claim("tokenVersion", tokenVersion)
                .claim(TYPE_CLAIM, tokenType)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis))
                .signWith(key)
                .compact();
    }

    /** 解析令牌，签名错误或过期时抛 JwtException；不替代数据库账号校验。 */
    public CurrentUser parse(String token) {
        Claims claims = parseClaims(token);
        return new CurrentUser(Long.valueOf(claims.getSubject()), claims.get("role", String.class));
    }

    /** 每次请求以数据库中的状态、角色和令牌版本为准。 */
    public CurrentUser authenticate(String token) {
        User user = loadValidUser(token, TYPE_ACCESS);
        return new CurrentUser(user.getId(), user.getRole());
    }

    /** 校验刷新令牌并返回当前数据库用户，供认证服务签发新访问令牌。 */
    public User authenticateRefresh(String token) {
        try {
            return loadValidUser(token, TYPE_REFRESH);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(401, "刷新令牌无效或已过期，请重新登录");
        }
    }

    private User loadValidUser(String token, String expectedType) {
        Claims claims = parseClaims(token);
        String actualType = claims.get(TYPE_CLAIM, String.class);
        // 历史访问令牌没有 tokenType，仍按访问令牌平滑兼容；刷新令牌必须显式标记。
        boolean validType = TYPE_REFRESH.equals(expectedType)
                ? TYPE_REFRESH.equals(actualType)
                : actualType == null || TYPE_ACCESS.equals(actualType);
        if (!validType) {
            throw new BizException(401, "令牌类型不正确");
        }

        Long userId = Long.valueOf(claims.getSubject());
        Number claimVersion = claims.get("tokenVersion", Number.class);
        long tokenVersion = claimVersion == null ? 0L : claimVersion.longValue();
        User user = userMapper.selectById(userId);
        long currentVersion = user == null || user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        if (user == null || !STATUS_ACTIVE.equals(user.getStatus()) || tokenVersion != currentVersion) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        return user;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public static boolean isInvalid(String token) {
        return token == null || token.isBlank();
    }

    public static boolean isTokenError(Throwable ex) {
        return ex instanceof JwtException || ex instanceof IllegalArgumentException;
    }
}
