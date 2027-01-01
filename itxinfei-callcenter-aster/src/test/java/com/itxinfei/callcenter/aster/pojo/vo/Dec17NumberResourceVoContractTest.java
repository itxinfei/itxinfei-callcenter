package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.DncSourceEnum;
import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberVO;
import com.itxinfei.callcenter.aster.service.impl.CallDncServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallDidServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallNumberServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * DEC-17 出参契约：DID / 禁呼名单 / 号码三个域改造后，VO 序列化结果不得再带基类内部字段。
 *
 * <p>这里钉住的是「防线本身」：谁往 VO 上加回 {@code tenantCode}/{@code createOrg}/
 * {@code params} 之类的基类字段，本测试立刻变红。</p>
 *
 * <p>三个域的号码都是运营数据而非凭据，按既有口径不掩码（日志侧 {@code PhoneMasker} 不受影响）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17NumberResourceVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** DID 出参的白名单字段，多一个少一个都算契约被改 */
    private static final String[] DID_KEYS = {
            "id", "phone", "trunkId", "routeId", "description", "enabled",
            "trunkName", "routeName", "createTime"
    };

    /** 禁呼名单出参的白名单字段 */
    private static final String[] DNC_KEYS = {
            "id", "phone", "source", "remark", "enabled", "createTime"
    };

    /** 号码出参的白名单字段 */
    private static final String[] NUMBER_KEYS = {
            "id", "phone", "type", "area", "enabled", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void didVONeverLeaksTenantInternals() throws Exception {
        DidVO vo = new DidVO();
        vo.setId(1L);
        vo.setPhone("13800000000");
        vo.setTrunkId(9L);
        vo.setRouteId(3L);
        vo.setTrunkName("移动线路");
        vo.setRouteName("默认呼入");
        vo.setEnabled(Boolean.TRUE);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        assertKeysAndNoInternals("DID", json.writeValueAsString(vo), DID_KEYS);
    }

    @Test
    void dncVONeverLeaksTenantInternals() throws Exception {
        DncVO vo = new DncVO();
        vo.setId(2L);
        vo.setPhone("13900000000");
        vo.setSource(DncSourceEnum.IMPORT);
        vo.setRemark("批量导入");
        vo.setEnabled(Boolean.TRUE);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        assertKeysAndNoInternals("禁呼名单", json.writeValueAsString(vo), DNC_KEYS);
    }

    @Test
    void numberVONeverLeaksTenantInternals() throws Exception {
        NumberVO vo = new NumberVO();
        vo.setId(4L);
        vo.setPhone("13700000000");
        vo.setType(NumberTypeEnum.CALLEE);
        vo.setArea("北京");
        vo.setEnabled(Boolean.TRUE);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        assertKeysAndNoInternals("号码", json.writeValueAsString(vo), NUMBER_KEYS);
    }

    /** 映射转换：只带业务字段，枚举类型、创建时间与列表展示名称都不丢 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        CallDidServiceImpl didService = new CallDidServiceImpl(null, null, null);
        CallDidDO did = new CallDidDO()
                .setPhone("13800000000")
                .setTrunkId(9L)
                .setRouteId(3L)
                .setTrunkName("移动线路")
                .setRouteName("默认呼入");
        did.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        DidVO didVO = (DidVO) ReflectionTestUtils.invokeMethod(didService, "toVO", did);

        assertEquals("移动线路", didVO.getTrunkName(), "中继名称是列表展示字段，不能丢");
        assertEquals("默认呼入", didVO.getRouteName(), "路由名称是列表展示字段，不能丢");
        assertEquals(Long.valueOf(9L), didVO.getTrunkId());
        assertEquals(LocalDateTime.of(2026, 12, 26, 10, 0), didVO.getCreateTime(), "创建时间不能丢");

        CallDncServiceImpl dncService = new CallDncServiceImpl(null, null);
        CallDncDO dnc = new CallDncDO()
                .setPhone("13900000000")
                .setSource(DncSourceEnum.MANUAL)
                .setEnabled(Boolean.TRUE);
        DncVO dncVO = (DncVO) ReflectionTestUtils.invokeMethod(dncService, "toVO", dnc);

        assertEquals(DncSourceEnum.MANUAL, dncVO.getSource(), "来源枚举须原样保留");
        assertEquals("13900000000", dncVO.getPhone(), "名单号码是运营数据，不做掩码");

        CallNumberServiceImpl numberService = new CallNumberServiceImpl(null, null);
        CallNumberDO number = new CallNumberDO()
                .setPhone("13700000000")
                .setType(NumberTypeEnum.CALLER)
                .setArea("北京");
        NumberVO numberVO = (NumberVO) ReflectionTestUtils.invokeMethod(numberService, "toVO", number);

        assertEquals(NumberTypeEnum.CALLER, numberVO.getType(), "号码类型枚举须原样保留");
        assertEquals("北京", numberVO.getArea());
    }

    private void assertKeysAndNoInternals(String domain, String body, String[] whitelist) throws Exception {
        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(whitelist), Set.copyOf(actualKeys),
                domain + "出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    domain + "出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
    }
}
