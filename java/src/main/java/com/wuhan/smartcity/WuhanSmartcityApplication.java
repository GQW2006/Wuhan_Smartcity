package com.wuhan.smartcity;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

@Slf4j
@SpringBootApplication
@MapperScan("com.wuhan.smartcity.mapper")
public class WuhanSmartcityApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(WuhanSmartcityApplication.class, args);
        Environment env = context.getEnvironment();
        String[] profiles = env.getActiveProfiles();
        log.info("启动完成 port={} profile={} cacheTtl={}s emptyTtl={}s",
                env.getProperty("server.port"),
                profiles.length == 0 ? "default" : String.join(",", profiles),
                env.getProperty("app.cache.ttl-seconds"),
                env.getProperty("app.cache.empty-ttl-seconds"));
    }
}
