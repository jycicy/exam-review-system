package com.examreview.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.examreview.common.Utc;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

@Configuration
public class MybatisPlusConfig {
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(AppProperties properties) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        DbType dbType = "h2".equalsIgnoreCase(properties.dbType()) ? DbType.H2 : DbType.MYSQL;
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(dbType));
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }

    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager manager) {
        return new TransactionTemplate(manager);
    }

    @Bean
    public MetaObjectHandler timeMetaHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                LocalDateTime now = Utc.now();
                if (metaObject.hasSetter("createdAt") && metaObject.getValue("createdAt") == null) {
                    this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
                }
                if (metaObject.hasSetter("updatedAt") && metaObject.getValue("updatedAt") == null) {
                    this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
                }
                if (metaObject.hasSetter("version") && metaObject.getValue("version") == null) {
                    this.setFieldValByName("version", 1, metaObject);
                }
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                if (metaObject.hasSetter("updatedAt")) {
                    this.setFieldValByName("updatedAt", Utc.now(), metaObject);
                }
            }
        };
    }
}
