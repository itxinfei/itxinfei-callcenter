package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.NumberPoolTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.aster.service.impl.CallNumberPoolServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallTrunkServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：号码池 / 线路中继两个域改造后，VO 序列化结果不得再带基类内部字段；
 * 中继的认证密码本就写侧-only，不得因为换成 VO 而变成可读。
 *
 * <p>这里钉住的是「防线本身」：谁往 VO 上加回 {@code tenantCode}/{@code createOrg}/
 * {@code params} 之类的基类字段，本测试立刻变红。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17NumberTrunkVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 号码池出参的白名单字段，多一个少一个都算契约被改 */
    private static final String[] NUMBER_POOL_KEYS = {
            "id", "name", "type", "description", "enabled", "createTime"
    };

    /** 中继出参的白名单字段，多一个少一个都算契约被改 */
    private static final String[] TRUNK_KEYS = {
            "id", "name", "trunkType", "connectType", "host", "port", "transport", "lineNumber",
            "authUsername", "fromUser", "fromDomain", "prefix", "addZero", "maxContacts",
            "waitAnswerSeconds", "description", "enabled", "endpoint", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void numberPoolVONeverLeaksTenantInternals() throws Exception {
        NumberPoolVO vo = new NumberPoolVO();
        vo.setId(1L);
        vo.setName("主叫显号池");
        vo.setType(NumberPoolTypeEnum.ROUND_ROBIN);
        vo.setDescription("外呼用");
        vo.setEnabled(Boolean.TRUE);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        String body = json.writeValueAsString(vo);

        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(NUMBER_POOL_KEYS), Set.copyOf(actualKeys),
                "号码池出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    "号码池出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
        assertTrue(body.contains("\"type\":2"), "取号策略枚举须保持数字口径，实际响应：" + body);
    }

    @Test
    void trunkVONeverLeaksTenantInternalsNorPassword() throws Exception {
        TrunkVO vo = new TrunkVO();
        vo.setId(9L);
        vo.setName("移动线路");
        vo.setTrunkType(TrunkTypeEnum.BOTH);
        vo.setConnectType(TrunkConnectTypeEnum.AUTH);
        vo.setHost("sip.example.com");
        vo.setPort(5060);
        vo.setTransport("udp");
        vo.setLineNumber("13800000000");
        vo.setAuthUsername("trunk_user");
        vo.setEndpoint("trunk_9");
        vo.setEnabled(Boolean.TRUE);

        String body = json.writeValueAsString(vo);

        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(TRUNK_KEYS), Set.copyOf(actualKeys),
                "中继出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    "中继出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
        assertFalse(body.contains("authPassword"), "认证密码应为写侧-only，实际响应：" + body);
    }

    /** 映射转换：只带业务字段，枚举类型、创建时间与派生端点都不丢 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        CallNumberPoolServiceImpl poolService = new CallNumberPoolServiceImpl(null, null, null, null);
        CallNumberPoolDO pool = new CallNumberPoolDO()
                .setName("主叫显号池")
                .setType(NumberPoolTypeEnum.RANDOM)
                .setEnabled(Boolean.TRUE);
        pool.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        NumberPoolVO poolVO = (NumberPoolVO) ReflectionTestUtils.invokeMethod(poolService, "toVO", pool);

        assertEquals("主叫显号池", poolVO.getName());
        assertEquals(NumberPoolTypeEnum.RANDOM, poolVO.getType(), "枚举类型须与实体一致，不能转成数字或字符串");
        assertEquals(LocalDateTime.of(2026, 12, 26, 10, 0), poolVO.getCreateTime(), "创建时间不能丢");

        CallTrunkServiceImpl trunkService = new CallTrunkServiceImpl(null, null, null, null, null);
        CallTrunkDO trunk = new CallTrunkDO()
                .setId(9L)
                .setName("移动线路")
                .setTrunkType(TrunkTypeEnum.OUTBOUND)
                .setConnectType(TrunkConnectTypeEnum.IP)
                .setHost("10.0.0.8")
                .setAuthPassword("secret-pw-placeholder");
        trunk.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        TrunkVO trunkVO = (TrunkVO) ReflectionTestUtils.invokeMethod(trunkService, "toVO", trunk);

        assertEquals("trunk_9", trunkVO.getEndpoint(), "路由目标用的派生端点必须保留");
        assertEquals(TrunkTypeEnum.OUTBOUND, trunkVO.getTrunkType());
        assertEquals(TrunkConnectTypeEnum.IP, trunkVO.getConnectType());
        assertEquals(LocalDateTime.of(2026, 12, 26, 10, 0), trunkVO.getCreateTime());
        assertFalse(hasDeclaredField(TrunkVO.class, "authPassword"), "中继出参不得声明认证密码字段");
    }

    private static boolean hasDeclaredField(Class<?> type, String fieldName) {
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (field.getName().equals(fieldName)) {
                return true;
            }
        }
        return false;
    }
}
