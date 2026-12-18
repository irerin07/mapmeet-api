package com.mapmeet.api;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MapmeetApiApplication {

	public static void main(String[] args) {
		// DB의 DATETIME은 모두 KST 기준이다
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
		SpringApplication.run(MapmeetApiApplication.class, args);
	}

}
