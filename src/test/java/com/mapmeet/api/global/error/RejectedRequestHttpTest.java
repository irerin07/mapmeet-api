package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * 컨트롤러에 닿기 전에 거절되는 요청도 다른 오류와 같은 모양으로 답한다. 톰캣의 본문 해석과 오류 처리를 거쳐야 드러나므로 MockMvc가 아니라 실제
 * HTTP로 확인한다
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "mapmeet.scheduling.enabled=false")
class RejectedRequestHttpTest extends IntegrationTestSupport {

	@LocalServerPort
	private int port;

	/** 파일이나 폼을 받는 API가 없다. 본문을 읽어 보지도 않으므로 깨진 본문도 같은 답을 받는다 */
	@ParameterizedTest
	@CsvSource({ "POST, /api/auth/login, multipart/form-data, x",
			"PUT, /api/meetings/1, application/x-www-form-urlencoded, a=%zz" })
	void 깨진_파일이나_폼_본문도_415_UNSUPPORTED_MEDIA_TYPE(String method, String path, String contentType, String body)
			throws Exception {
		assertError(send(method, path, contentType, body), 415, "UNSUPPORTED_MEDIA_TYPE");
	}

	/** 401이면 화면이 토큰을 재발급받아 같은 요청을 되풀이한다. '//'는 모임 번호를 빠뜨린 주소다 */
	@ParameterizedTest
	@ValueSource(
			strings = { "/api/meetings//participations/me/cancel", "/api/meetings/1;x=1/participations/me/cancel" })
	void 방화벽이_거절한_주소는_로그인했으면_400_INVALID_REQUEST(String path) throws Exception {
		assertError(send("POST", path, "application/json", ""), 400, "INVALID_REQUEST");
	}

	/** 톰캣이 앱에 넘기지 않고 거절하는 주소다. 톰캣의 기본 답은 HTML이라 화면이 code를 읽을 수 없다 */
	@ParameterizedTest
	@ValueSource(strings = { "/api/meetings/1%2F2", "/api/meetings/1%5C2", "/api/meetings/1%00" })
	void 톰캣이_거절한_주소도_400_INVALID_REQUEST(String path) throws Exception {
		HttpResponse<String> response = send("GET", path, "application/json", "");

		assertError(response, 400, "INVALID_REQUEST");
		assertThat(response.headers().firstValue("Content-Type")).hasValue("application/json");
	}

	/** HttpClient는 이런 요청을 보낼 수 없어 소켓으로 보낸다. 버전을 알려 주면 그 버전의 약점을 찾기 쉬워진다 */
	@ParameterizedTest
	@CsvSource({ "CONNECT localhost:80 HTTP/1.1, 501", "GET /api/categories HTTP/2.5, 505" })
	void 톰캣의_다른_오류는_상태를_그대로_두고_버전을_드러내지_않는다(String requestLine, int status) throws Exception {
		try (Socket socket = new Socket("localhost", this.port)) {
			socket.getOutputStream()
				.write((requestLine + "\r\nHost: localhost\r\nConnection: close\r\n\r\n")
					.getBytes(StandardCharsets.US_ASCII));
			String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

			assertThat(response).startsWith("HTTP/1.1 " + status).doesNotContain("Apache Tomcat", "INVALID_REQUEST");
		}
	}

	private static void assertError(HttpResponse<String> response, int status, String code) {
		assertThat(response.statusCode()).isEqualTo(status);
		assertThat(response.body()).contains("\"code\":\"" + code + "\"");
	}

	private HttpResponse<String> send(String method, String path, String contentType, String body) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + path))
			.header("Authorization", auth.bearer(fixtures.member()))
			.header("Content-Type", contentType)
			.method(method, HttpRequest.BodyPublishers.ofString(body))
			.build();

		try (HttpClient client = HttpClient.newHttpClient()) {
			return client.send(request, HttpResponse.BodyHandlers.ofString());
		}
	}

}
