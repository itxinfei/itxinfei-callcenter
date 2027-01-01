package com.itxinfei.callcenter.platform.boot.config;

import com.itxinfei.callcenter.platform.boot.transaction.TransactionProperties;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.aop.Advisor;
import org.springframework.aop.aspectj.AspectJExpressionPointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.interceptor.*;

/**
 * 事务装配：按方法名前缀匹配的只读/读写事务属性，并挂到事务拦截器上。
 *
 * @author itxinfei（心飞为你飞）
 */
@Aspect
@AutoConfiguration
@EnableTransactionManagement
@EnableConfigurationProperties(TransactionProperties.class)
@ConditionalOnProperty(prefix = "itxinfei-callcenter.transaction", name = "auto", havingValue = "true", matchIfMissing = true)
public class TransactionConfig {

    @Bean
    public TransactionAttributeSource source(
            ObjectProvider<AnnotationTransactionAttributeSource> annotationSourceProvider) {
        // 写方法：默认传播行为、非只读
        DefaultTransactionAttribute writeAttribute = new DefaultTransactionAttribute();
        writeAttribute.setPropagationBehavior(0);
        // 读方法：默认传播行为、只读
        DefaultTransactionAttribute readAttribute = new DefaultTransactionAttribute();
        readAttribute.setPropagationBehavior(0);
        readAttribute.setReadOnly(true);

        NameMatchTransactionAttributeSource nameMatch = new NameMatchTransactionAttributeSource();
        nameMatch.addTransactionalMethod("add*", writeAttribute);
        nameMatch.addTransactionalMethod("save*", writeAttribute);
        nameMatch.addTransactionalMethod("del*", writeAttribute);
        nameMatch.addTransactionalMethod("update*", writeAttribute);
        nameMatch.addTransactionalMethod("exec*", writeAttribute);
        nameMatch.addTransactionalMethod("set*", writeAttribute);
        nameMatch.addTransactionalMethod("insert*", writeAttribute);
        nameMatch.addTransactionalMethod("import*", writeAttribute);
        nameMatch.addTransactionalMethod("get*", readAttribute);
        nameMatch.addTransactionalMethod("query*", readAttribute);
        nameMatch.addTransactionalMethod("find*", readAttribute);
        nameMatch.addTransactionalMethod("list*", readAttribute);
        nameMatch.addTransactionalMethod("count*", readAttribute);
        nameMatch.addTransactionalMethod("is*", readAttribute);

        AnnotationTransactionAttributeSource annotationSource =
                annotationSourceProvider.getIfAvailable(AnnotationTransactionAttributeSource::new);
        return new CompositeTransactionAttributeSource(
                new TransactionAttributeSource[]{annotationSource, nameMatch});
    }

    @Bean
    @ConditionalOnBean(TransactionInterceptor.class)
    public Advisor txAdviceAdvisor(TransactionAttributeSource source,
                                   TransactionInterceptor transactionInterceptor,
                                   TransactionProperties transactionProperties) {
        AspectJExpressionPointcut pointcut = new AspectJExpressionPointcut();
        pointcut.setExpression("( " + transactionProperties.getExecution()
                + " ) && !@annotation(org.springframework.transaction.annotation.Transactional)");
        transactionInterceptor.setTransactionAttributeSource(source);
        return new DefaultPointcutAdvisor(pointcut, transactionInterceptor);
    }
}
