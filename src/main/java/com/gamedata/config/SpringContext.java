package com.gamedata.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

@Slf4j
public final class SpringContext {

    @Getter
    private static ApplicationContext context;

    private SpringContext() {
    }

    public static void initialize() {
        if (context == null) {
            log.info("Initializing Spring ApplicationContext...");
            context = new AnnotationConfigApplicationContext(AppConfig.class);
            log.info("Spring ApplicationContext initialized successfully");
        }
    }

    public static <T> T getBean(Class<T> beanClass) {
        if (context == null) {
            throw new IllegalStateException("Spring ApplicationContext not initialized. Call initialize() first.");
        }
        return context.getBean(beanClass);
    }

    public static void close() {
        if (context instanceof AnnotationConfigApplicationContext ctx) {
            log.info("Closing Spring ApplicationContext...");
            ctx.close();
            log.info("Spring ApplicationContext closed");
        }
    }
}
