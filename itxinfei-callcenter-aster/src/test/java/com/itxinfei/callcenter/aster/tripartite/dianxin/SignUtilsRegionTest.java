package com.itxinfei.callcenter.aster.tripartite.dianxin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 电信签名 region 可配置自检
 *
 * <p>SignUtils.get 会把 region 拼进 teleai-cloud-auth-v1/{appId}/{region}/{ts}/180000 作为签名前缀，
 * 这里用离线方式锁定两点：region 必须出现在签名串里，且不同 region 不能共用同一结果。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class SignUtilsRegionTest {

    private static final String APP_ID = "test-app";
    private static final String APP_KEY = "test-key";
    private static final String PATH = "/aipaas/voice/v1/tts/supernaturalrt";

    @Test
    void signatureCarriesGivenRegion() {
        String auth = SignUtils.get(APP_ID, APP_KEY, "NM", PATH);
        assertTrue(auth.startsWith("teleai-cloud-auth-v1/" + APP_ID + "/NM/"),
                "签名串必须带传入的 region，实际=" + auth);
    }

    @Test
    void differentRegionProducesDifferentSignature() {
        String nm = SignUtils.get(APP_ID, APP_KEY, "NM", PATH);
        String bj = SignUtils.get(APP_ID, APP_KEY, "BJ", PATH);
        assertTrue(bj.startsWith("teleai-cloud-auth-v1/" + APP_ID + "/BJ/"),
                "换 region 后签名前缀应变化，实际=" + bj);
        assertNotEquals(nm, bj, "不同 region 不得复用同一个签名");
    }
}
