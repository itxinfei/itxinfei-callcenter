package com.itxinfei.callcenter.platform.boot.transaction;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 事务配置：是否开启按方法名匹配的声明式事务，以及 AOP 切入点表达式。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.transaction")
public class TransactionProperties {

    /** 是否自动装配事务切面，默认开启 */
    private Boolean auto = true;

    /** AOP 切入点表达式 */
    private String execution = "execution(* com.itxinfei.callcenter.platform.dbs.service.BaseService+.*(..))";
}
