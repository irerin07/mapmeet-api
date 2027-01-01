package com.mapmeet.api.global.error;

import java.io.IOException;
import java.io.UncheckedIOException;

import jakarta.servlet.http.HttpServletResponse;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ErrorReportValve;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.http.MediaType;

/**
 * 톰캣이 앱에 넘기지 않고 400으로 거절한 요청(예: 주소의 %2F, %00)도 다른 오류와 같은 모양으로 답한다.
 * GlobalExceptionHandler는 앱에 들어온 요청만 다룬다
 */
public class JsonErrorReportValve extends ErrorReportValve {

	private final JsonMapper jsonMapper;

	public JsonErrorReportValve(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	@Override
	protected void report(Request request, Response response, Throwable throwable) {
		// 다음 차례인 Spring Boot의 밸브가 답한다. super.report를 부르면 이 밸브의 기본 설정대로 톰캣 버전과 예외 내용을 보여
		// 준다
		if (response.getStatus() != HttpServletResponse.SC_BAD_REQUEST) {
			return;
		}

		// 앱이 이미 답을 썼거나 알린 오류면 건드리지 않는다 (ErrorReportValve.report와 같은 조건)
		if (response.getContentWritten() > 0 || !response.setErrorReported()) {
			return;
		}

		try {
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.getOutputStream()
				.write(this.jsonMapper.writeValueAsBytes(ErrorResponse.of(ErrorCode.INVALID_REQUEST)));
			response.finishResponse();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
