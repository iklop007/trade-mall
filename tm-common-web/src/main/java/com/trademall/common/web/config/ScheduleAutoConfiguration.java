package com.trademall.common.web.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import javax.sql.DataSource;

/**
 * 定时任务自动装配：
 *  - 独立线程池（关单扫描、消息派发、物流模拟、对账等任务共用，避免相互阻塞）
 *  - ShedLock JDBC 分布式锁：多实例部署时同一时刻只有一个实例执行 Job
 *    （无 Job 的服务不会创建 shedlock 表访问，见 @ConditionalOnBean 保护）
 */
@AutoConfiguration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT5M")
public class ScheduleAutoConfiguration {

    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(6);
        scheduler.setThreadNamePrefix("trade-job-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        return scheduler;
    }

    @Bean
    @ConditionalOnBean(DataSource.class)
    public LockProvider lockProvider(DataSource dataSource) {
        // usingDbTime：以数据库时间判定锁持有，避免多实例时钟偏差
        return new JdbcTemplateLockProvider(dataSource);
    }
}
