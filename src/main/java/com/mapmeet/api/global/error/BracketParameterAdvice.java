package com.mapmeet.api.global.error;

import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.context.request.WebRequest;

/**
 * 이름에 대괄호가 있는 쿼리 파라미터(categoryId[]=1)를 막는다. 이 API는 여러 값을 같은 이름을 반복해서 받는데, Spring은 요청 객체에
 * 담을 때 대괄호 이름도 받아들여 첫 값만 남기거나(200인데 틀린 결과) 처리하지 못한 예외(500)를 낸다
 */
@ControllerAdvice
public class BracketParameterAdvice {

	@InitBinder
	void rejectBracketNames(WebDataBinder binder, WebRequest request) {
		if (request.getParameterMap().keySet().stream().anyMatch((name) -> name.contains("["))) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
	}

}
