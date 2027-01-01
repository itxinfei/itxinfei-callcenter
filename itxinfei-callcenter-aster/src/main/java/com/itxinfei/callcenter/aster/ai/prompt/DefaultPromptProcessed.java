package com.itxinfei.callcenter.aster.ai.prompt;

import lombok.extern.slf4j.Slf4j;

/**
 * 默认提示词处理
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class DefaultPromptProcessed implements PromptProcessed {

    @Override
    public String process(String contextKey) {
        return contextKey;
    }

}
