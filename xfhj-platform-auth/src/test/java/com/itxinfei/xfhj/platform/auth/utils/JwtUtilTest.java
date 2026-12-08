package com.itxinfei.xfhj.platform.auth.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;

import static com.itxinfei.xfhj.platform.constants.TokenConstant.TOKEN_PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JWT 工具口径：
 * <ul>
 *   <li>createJwt 生成的令牌必须能被 parseJwt 原样解回（签名密钥一致）</li>
 *   <li>过期令牌解析为 null（ExpiredJwtException 被吞掉，网关据此回 401）</li>
 *   <li>空/空白令牌解析为 null；格式非法的令牌按 JWT 异常上抛（当前实现只吞过期，这里锁定该行为）</li>
 *   <li>parsingToken 只在长度足够且带前缀时剥前缀</li>
 * </ul>
 */
class JwtUtilTest {

    @Test
    void createThenParseRoundTripsClaims() {
        Map<String, Object> claims = Map.of(
                "id", 1L,
                "loginId", "admin",
                "roleIds", new Long[]{1L},
                "tenantCode", "000000");

        String token = JwtUtil.createJwt(claims, 600);

        assertNotNull(token);
        Claims parsed = JwtUtil.parseJwt(token);
        assertNotNull(parsed);
        assertEquals("admin", parsed.get("loginId"));
        assertEquals("000000", parsed.get("tenantCode"));
        // jwt id 取 param 的 id
        assertEquals("1", parsed.getId());
    }

    @Test
    void expiredTokenParsesAsNull() {
        String token = JwtUtil.createJwt(Map.of("id", 1L), -10);

        assertNull(JwtUtil.parseJwt(token), "过期令牌应解析为 null");
    }

    @Test
    void blankTokenParsesAsNull() {
        // null 被 Lombok @NonNull 拦下抛 NPE；空/空白走 Fc.isBlank 分支返回 null
        assertThrows(NullPointerException.class, () -> JwtUtil.parseJwt(null));
        assertNull(JwtUtil.parseJwt(""));
        assertNull(JwtUtil.parseJwt("   "));
    }

    @Test
    void malformedTokenPropagatesJwtException() {
        // 当前 parseJwt 只捕获 ExpiredJwtException；验签/格式错误会直接上抛。
        // 调用方（boot/gateway 过滤器）依赖这点让非法令牌走失败路径，锁定避免被静默改宽。
        assertThrows(JwtException.class, () -> JwtUtil.parseJwt("not-a-jwt"));
    }

    @Test
    void parsingTokenStripsPrefixOnlyWhenWellFormed() {
        String raw = "eyJhbGciOiJIUzI1NiJ9.payload.signature";
        assertEquals(raw, JwtUtil.parsingToken(TOKEN_PREFIX + " " + raw));

        // 无前缀返回空串；恰好等于前缀+分隔符长度（不足以再截出字符）也返回空串
        assertEquals("", JwtUtil.parsingToken(raw));
        assertEquals("", JwtUtil.parsingToken(TOKEN_PREFIX + " "));
        assertEquals("", JwtUtil.parsingToken(""));
    }

    @Test
    void createdTokenExpiresAroundGivenSeconds() {
        long before = System.currentTimeMillis();
        String token = JwtUtil.createJwt(Map.of("id", 1L), 600);
        Claims parsed = JwtUtil.parseJwt(token);

        Date exp = parsed.getExpiration();
        long diffSeconds = (exp.getTime() - before) / 1000;
        assertTrue(diffSeconds >= 595 && diffSeconds <= 605,
                "过期时间应约等于 now+600s，实际差 " + diffSeconds);
    }
}
