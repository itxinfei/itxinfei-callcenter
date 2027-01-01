package com.itxinfei.callcenter.platform.dbs.datascope;

import com.mybatisflex.core.dialect.DbType;
import com.mybatisflex.core.dialect.DialectFactory;
import com.mybatisflex.core.dialect.IDialect;
import com.itxinfei.callcenter.platform.dbs.datascope.handler.DataScopeHandler;
import com.itxinfei.callcenter.platform.util.user.UserConfig;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

import java.util.Arrays;

/**
 * 数据权限配置
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration
// UserConfiguration 用 HIGHEST_PRECEDENCE 注册 UserConfig，这里紧随其后，保证 @ConditionalOnBean 评估时已存在
@AutoConfigureOrder(Ordered.HIGHEST_PRECEDENCE + 10)
@ConditionalOnProperty(value = {"itxinfei-callcenter.datascope.enable"}, matchIfMissing = true)
public class DataScopeConfig {


    /**
     * 创建数据权限处理器
     * 目前只实现MYSQL系列
     * @param userConfig 登录用户信息
     * @return 数据库方言
     */
    @Bean("dataScopeHandler")
    @ConditionalOnMissingBean
    @ConditionalOnBean(UserConfig.class)
    public IDialect dialect(UserConfig userConfig) {
        IDialect dialect = new DataScopeHandler(userConfig);
        registerDataScope(dialect);
        return dialect;
    }

    /**
     * 配置数据权限拦截器
     **/
    public void registerDataScope(IDialect dialect) {
        // 注册数据权限
        DbType[] supportedDbTypes = {
            DbType.MYSQL, DbType.H2, DbType.MARIADB, DbType.OSCAR, DbType.XUGU,
            DbType.OCEAN_BASE, DbType.CUBRID, DbType.GOLDILOCKS, DbType.CSIIDB,
            DbType.HIVE, DbType.DORIS, DbType.GOLDENDB, DbType.SUNDB, DbType.YASDB
        };
        Arrays.stream(supportedDbTypes)
            .forEach(dbType -> DialectFactory.registerDialect(dbType, dialect));
    }
}
