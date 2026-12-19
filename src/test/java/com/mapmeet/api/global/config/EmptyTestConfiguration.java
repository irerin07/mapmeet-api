package com.mapmeet.api.global.config;

import org.springframework.context.annotation.Configuration;

/**
 * 빈이 하나도 없는 설정. 앱 전체(DB 포함)를 띄우지 않고 시작 단계의 동작만 확인할 때 SpringApplication의 시작 클래스로 쓴다.
 */
@Configuration(proxyBeanMethods = false)
public class EmptyTestConfiguration {

}
