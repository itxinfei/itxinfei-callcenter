package com.itxinfei.callcenter.platform.auth.utils;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;

import static com.itxinfei.callcenter.platform.constants.TokenConstant.TOKEN_PREFIX;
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
 *   <li>空/空白令牌解析为 null；篡改签名与畸形结构同样解析为 null（防止解析异常穿透成 502 并回显内部信息）</li>
 *   <li>parsingToken 只在长度足够且带前缀时剥前缀</li>
 * </ul>
 */
class JwtUtilTest {

    @BeforeAll
    static void initJwtSecret() {
        // 生产由环境变量 ITXINFEI_CALLCENTER_JWT_SECRET 注入；单测自带一次性的本地密钥，不依赖外部环境
        JwtSecrets.init("itxinfei-callcenter-unit-test-jwt-secret-0123456789");
    }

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
    void malformedTokenParsesAsNull() {
        // 畸形结构不得上抛：网关/全局处理器会把异常包成 502 并回显解析细节
        assertNull(JwtUtil.parseJwt("not-a-jwt"));
    }

    @Test
    void tamperedSignatureParsesAsNull() {
        String token = JwtUtil.createJwt(Map.of("id", 1L), 600);
        // 篡改 payload 最后一个字符，保持三段结构不变，验签必然失败
        String tampered = token.substring(0, token.length() - 2) + "AA";

        assertNull(JwtUtil.parseJwt(tampered), "验签失败的令牌应解析为 null");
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
