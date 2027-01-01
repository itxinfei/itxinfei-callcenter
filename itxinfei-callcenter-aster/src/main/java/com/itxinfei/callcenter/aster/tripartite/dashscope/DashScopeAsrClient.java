package com.itxinfei.callcenter.aster.tripartite.dashscope;

import com.itxinfei.callcenter.aster.tripartite.property.DashScopeAsrOption;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.AsrResult;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.platform.util.StringUtil;

import java.io.PipedInputStream;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * DashScope 实时 ASR 代理客户端
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class DashScopeAsrClient implements AsrClient {

    /**
     * FUN模型标识
     */
    private static final String MODEL_FUN = "fun";
    /**
     * Paraformer模型标识
     */
    private static final String MODEL_PARAFORMER = "paraformer";

    private final AsrClient asrClient;

    /**
     * 合并配置：将 Spring Bean（配置文件值）与页面传入的 asrOption（动态覆盖值）合并。
     * asrOption 中非 null 的字段会覆盖配置文件的对应字段。
     */
    private static DashScopeProperty merged(DashScopeAsrOption asrOption) {
        // 复制 Bean 到新对象，避免污染全局配置
        DashScopeProperty target = BeanUtil.copyProperties(
                SpringUtil.getBean(DashScopeProperty.class), DashScopeProperty.class);
        // 深拷贝嵌套 asrOption，切断与全局 Bean 的引用，防止后续写操作污染全局配置
        target.setAsrOption(BeanUtil.copyProperties(
                SpringUtil.getBean(DashScopeProperty.class).getAsrOption(), DashScopeProperty.AsrOption.class));

        // 顶层字段覆盖（apiKey、websocketUrl），忽略 null、空字符串及纯空白字符串
        BeanUtil.copyProperties(asrOption, target, DashScopeOptionCopies.IGNORE_BLANK_STRING);
        // 嵌套 asrOption 字段覆盖（model、language、VAD 等），忽略 null、空字符串及纯空白字符串
        BeanUtil.copyProperties(asrOption, target.getAsrOption(), DashScopeOptionCopies.IGNORE_BLANK_STRING);
        return target;
    }

    public DashScopeAsrClient(DashScopeAsrOption asrOption) {
        DashScopeProperty property = merged(asrOption);
        if (StringUtil.containsAnyIgnoreCase(property.getAsrOption().getModel(), MODEL_FUN, MODEL_PARAFORMER)) {
            asrClient = new DashScopeFunAsrClient(property);
        } else {
            asrClient = new DashScopeQwenAsrClient(property);
        }
    }

    public DashScopeAsrClient() {
        DashScopeProperty property = SpringUtil.getBean(DashScopeProperty.class);
        if (StringUtil.containsAnyIgnoreCase(property.getAsrOption().getModel(), MODEL_FUN, MODEL_PARAFORMER)) {
            asrClient = new DashScopeFunAsrClient(property);
        } else {
            asrClient = new DashScopeQwenAsrClient(property);
        }
    }

    @Override
    public AsrResult process(PipedInputStream pipedInput,
                              AtomicReference<Function<String, Boolean>> dataReference) throws InterruptedException {
        return asrClient.process(pipedInput, dataReference);
    }

    @Override
    public void close() {
        asrClient.close();
    }

}
