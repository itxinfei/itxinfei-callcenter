package com.itxinfei.callcenter.aster.listener;

import org.asteriskjava.manager.AsteriskMapping;
import org.asteriskjava.manager.event.UserEvent;
import com.itxinfei.callcenter.aster.service.support.AmdDetector;

/**
 * dialplan 宏 {@code UserEvent(itxinfei-callcenter-amd, ...)} 对应的 AMI 事件。
 *
 * <p>自定义头按「setter 名全小写」匹配，所以 {@code LinkedId}/{@code Status} 能直接落到这两个字段；
 * 必须注册到 asterisk-java（{@code registerUserEventClass}）才会被实例化，
 * 否则未知用户事件只会得到一个丢光自定义头的 {@code ManagerEvent}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@AsteriskMapping(AmdDetector.AMD_EVENT)
public class AmdEvent extends UserEvent {

    private String linkedId;
    private String status;

    public AmdEvent(Object source) {
        super(source);
    }

    public String getLinkedId() {
        return linkedId;
    }

    public void setLinkedId(String linkedId) {
        this.linkedId = linkedId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
