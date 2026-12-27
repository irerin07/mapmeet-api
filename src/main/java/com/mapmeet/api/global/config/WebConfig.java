package com.mapmeet.api.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 응답은 늘 JSON이다. Accept 헤더를 따르면, 줄 수 없는 형식을 원한 요청은 저장까지 끝낸 뒤 응답을 만들다 실패해 클라이언트가 실패로 안다.
 * 서버는 이 헤더를 무시할 수 있다 (RFC 9110 12.4.1절)
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

	@Override
	public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
		configurer.ignoreAcceptHeader(true).defaultContentType(MediaType.APPLICATION_JSON);
	}

}
