package com.tserp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * TSERP 主应用
 *
 * @author tserp
 */
@SpringBootApplication
@MapperScan("com.tserp.**.mapper")
@EnableScheduling
public class TserpApplication {

    public static void main(String[] args) {
        SpringApplication.run(TserpApplication.class, args);
    }
}
