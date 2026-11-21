package com.examreview;

import com.examreview.config.AppProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.examreview.mapper")
@EnableConfigurationProperties(AppProperties.class)
public class ExamReviewApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExamReviewApplication.class, args);
    }
}
