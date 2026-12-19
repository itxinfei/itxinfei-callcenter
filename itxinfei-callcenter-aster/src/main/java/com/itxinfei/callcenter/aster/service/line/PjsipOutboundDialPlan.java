package com.itxinfei.callcenter.aster.service.line;

import org.springframework.stereotype.Component;

/**
 * 默认 PJSIP 拨号串：与改造前完全一致，保证现有 Asterisk 外呼不回归。
 *
 * @author itxinfei
 */
@Component
public class PjsipOutboundDialPlan implements OutboundDialPlan {

    @Override
    public String buildChannel(String endpointId, String dialPhone) {
        return "PJSIP/" + dialPhone + "@" + endpointId;
    }
}
