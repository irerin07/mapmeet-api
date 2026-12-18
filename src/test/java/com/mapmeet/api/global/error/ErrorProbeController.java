package com.mapmeet.api.global.error;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 예상 못 한 오류 응답 확인용 컨트롤러 (테스트 소스에만 있다) */
@RestController
public class ErrorProbeController {

	@GetMapping("/test/error")
	public String fail() {
		throw new IllegalStateException("내부 정보가 담긴 예외 메시지");
	}

}
