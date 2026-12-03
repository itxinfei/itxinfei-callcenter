package com.itxinfei.xfhj.platform.boot.transaction;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 事务配置：是否开启按方法名匹配的声明式事务，以及 AOP 切入点表达式。
 *
 * @author mr.g
 */
@Data
@ConfigurationProperties(prefix = "xfhj.transaction")
public class TransactionProperties {

    /** 是否自动装配事务切面，默认开启 */
    private Boolean auto = true;

    /** AOP 切入点表达式 */
    private String execution = "execution(* com.itxinfei.xfhj.platform.dbs.service.BaseService+.*(..))";
}
