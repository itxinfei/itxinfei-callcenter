package com.itxinfei.callcenter.aster.realtime.model;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 端对端实时模型适配策略工厂
 * <br/>
 * 启动时自动收集 Spring 容器中所有 {@link RealtimeModelAdapter} 实现，
 * 运行期按智能体配置的厂商（provider）路由到对应策略：
 * <ul>
 *   <li>厂商不区分大小写</li>
 *   <li>同一厂商多个适配器（不同协议）时，取第一个 {@link RealtimeModelAdapter#supports} 通过的实现</li>
 * </ul>
 * 新增厂商/协议只需新增适配器 Bean，无需改动本工厂与编排层。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class RealtimeModelAdapterFactory {

    private final List<RealtimeModelAdapter> adapters;

    public RealtimeModelAdapterFactory(List<RealtimeModelAdapter> adapters) {
        this.adapters = adapters;
        log.info("[Realtime] 已注册端对端实时模型适配器: {}",
                adapters.stream().map(a -> a.provider() + "(" + a.getClass().getSimpleName() + ")").toList());
    }

    /**
     * 按配置解析适配策略
     *
     * @param config 会话配置
     * @return 匹配的适配器
     * @throws IllegalStateException 未找到匹配适配器
     */
    public RealtimeModelAdapter resolve(RealtimeSessionConfig config) {
        String protocol = Fc.isBlank(config.getProtocol()) ? "openai-realtime" : config.getProtocol().trim();
        // 一级路由：按接入协议（同协议家族换厂商只改后台数据）
        for (RealtimeModelAdapter adapter : adapters) {
            if (protocol.equalsIgnoreCase(adapter.protocol()) && adapter.supports(config)) {
                return adapter;
            }
        }
        String provider = config.getProvider();
        if (Fc.isBlank(provider)) {
            throw new IllegalStateException("未找到协议[" + protocol + "]对应的实时模型适配器, 且未配置厂商(provider)");
        }
        // 二级兜底：按厂商（兼容未填 protocol 的存量数据）
        for (RealtimeModelAdapter adapter : adapters) {
            if (provider.equalsIgnoreCase(adapter.provider()) && adapter.supports(config)) {
                log.warn("[Realtime] 协议[{}]未注册适配器, 按厂商[{}]兜底路由, 建议在模型配置里补齐接入协议", protocol, provider);
                return adapter;
            }
        }
        throw new IllegalStateException("未找到协议[" + protocol + "]或厂商[" + provider + "]对应的端对端实时模型适配器, 请确认已注册对应 RealtimeModelAdapter 实现");
    }
}
