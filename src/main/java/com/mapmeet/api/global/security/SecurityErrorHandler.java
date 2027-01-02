package com.mapmeet.api.global.security;

import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Spring Security가 거절한 요청(401·403, 방화벽이 막은 주소)을 GlobalExceptionHandler로 넘겨, 다른 오류와 같은
 * {"error": {...}} 모양으로 응답한다
 */
@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler, RequestRejectedHandler {

	/** 토큰은 맞지만 영구 정지된 회원이라 로그인시키지 않은 요청에 붙는 표시 */
	static final String BANNED_ATTRIBUTE = SecurityErrorHandler.class.getName() + ".BANNED";

	private final HandlerExceptionResolver resolver;

	public SecurityErrorHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	/** 로그인하지 않은 요청. 영구 정지된 회원이면 다시 로그인하라고 하지 않고 정지 사실을 알린다 */
	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) {
		Exception reason = (request.getAttribute(BANNED_ATTRIBUTE) != null) ? new ApiException(ErrorCode.BANNED_MEMBER)
				: authException;
		this.resolver.resolveException(request, response, null, reason);
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) {
		this.resolver.resolveException(request, response, null, accessDeniedException);
	}

	/** 회원 상태를 확인하다 난 오류 (DB 연결을 얻지 못함 등). 필터에서 난 예외는 컨트롤러의 예외처럼 저절로 처리되지 않는다 */
	void handleFailure(HttpServletRequest request, HttpServletResponse response, RuntimeException failure) {
		this.resolver.resolveException(request, response, null, failure);
	}

	/** 기본 처리는 sendError라 오류 화면을 다시 부르는데, 거기에는 로그인 정보가 없어 401로 바뀐다 */
	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			RequestRejectedException requestRejectedException) {
		this.resolver.resolveException(request, response, null, requestRejectedException);
	}

}
