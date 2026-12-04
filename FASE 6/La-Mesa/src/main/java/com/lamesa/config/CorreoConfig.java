package com.lamesa.config;

import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration @Profile("mysql") @EnableAsync
public class CorreoConfig {
    @Bean(name="correoExecutor") ThreadPoolTaskExecutor correoExecutor() {
        var executor=new ThreadPoolTaskExecutor();executor.setCorePoolSize(1);executor.setMaxPoolSize(2);executor.setQueueCapacity(50);executor.setThreadNamePrefix("correo-");return executor;
    }
}
