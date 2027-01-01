package com.itxinfei.callcenter.aster.internal.agi.fastagi;

import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ReflectUtil;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import org.asteriskjava.fastagi.AgiScript;
import com.itxinfei.callcenter.aster.constants.AsrAudioConstants;
import com.itxinfei.callcenter.aster.internal.agi.annotation.Agi;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AGI抽象脚本
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public abstract class AgiAbstractScript implements AgiScript {

    public void service(final AgiRequest request, final AgiChannel channel) {
        // 实例化AgiSupport
        Agi agi = AnnotationUtil.getAnnotation(this.getClass(), Agi.class);
        AgiSupport agiSupport = ReflectUtil.newInstance(agi.support(),
                channel, request, Thread.currentThread());

        // 挂机处理幂等化：事件回调与兜底巡检可能同时命中同一挂机
        final AtomicBoolean hangupHandled = new AtomicBoolean(false);
        final String uniqueId = agiSupport.getUniqueId();
        final Runnable onHangup = () -> {
            AgiHangupFallbackWatcher.unwatch(uniqueId);
            if (!hangupHandled.compareAndSet(false, true)) {
                return;
            }
            hangup(agiSupport);
            // 挂断后0.5秒清除
            ThreadUtil.sleep(AsrAudioConstants.HANGUP_CLEANUP_DELAY_MS);
            agiSupport.clear();
        };

        // 主路径：AMI 挂机事件到达即毫秒级触发（原先依赖固定 1 秒轮询，最坏延迟 1 秒）
        agiSupport.registerHangupCallback(onHangup);

        // 兜底巡检：事件丢失（AMI 断连/未订阅）时仍能收尾。
        // 不再每通呼叫往媒体池提交一个 sleep 死循环——并发超过池容量时它会被 CallerRunsPolicy
        // 退回 AGI 协议线程执行，把整条语音链路拖死（实测 105 通并发全部卡在 AGI）
        AgiHangupFallbackWatcher.watch(uniqueId, agiSupport, onHangup);

        service(agiSupport);
    }

    /**
     * 电话挂断
     */
    public abstract void hangup(final AgiSupport agiSupport);

    /**
     * 实现服务
     * @param agiSupport AGI支持
     */
    public abstract void service(final AgiSupport agiSupport);

}
