package com.mapmeet.api.global.config;

import com.mapmeet.api.global.security.AccountAccessReader;
import com.mapmeet.api.global.security.JwtAuthenticationFilter;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.global.security.SecurityErrorHandler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenProvider tokenProvider,
			AccountAccessReader accountAccessReader, SecurityErrorHandler securityErrorHandler) throws Exception {
		http.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health", "/api/auth/**")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/categories", "/api/meeting-counts")
				.permitAll()
				.requestMatchers("/api/admin/**")
				.hasRole("ADMIN")
				.anyRequest()
				.authenticated())
			.exceptionHandling(
					ex -> ex.authenticationEntryPoint(securityErrorHandler).accessDeniedHandler(securityErrorHandler))
			.addFilterBefore(new JwtAuthenticationFilter(tokenProvider, accountAccessReader, securityErrorHandler),
					UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	/** 기본은 bcrypt. 저장값 앞에 {bcrypt}가 붙어 나중에 알고리즘을 바꿀 수 있다 */
	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

}
