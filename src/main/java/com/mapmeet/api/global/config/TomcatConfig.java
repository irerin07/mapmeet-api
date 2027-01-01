package com.mapmeet.api.global.config;

import com.mapmeet.api.global.error.JsonErrorReportValve;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.tomcat.ConfigurableTomcatWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TomcatConfig {

	/** 나중에 더한 것이 먼저 오류를 처리하므로, 톰캣과 Spring Boot의 기본 HTML 오류 화면보다 앞선다 */
	@Bean
	WebServerFactoryCustomizer<ConfigurableTomcatWebServerFactory> jsonErrorReport(JsonMapper jsonMapper) {
		return (factory) -> factory.addContextCustomizers(
				(context) -> context.getParent().getPipeline().addValve(new JsonErrorReportValve(jsonMapper)));
	}

}
