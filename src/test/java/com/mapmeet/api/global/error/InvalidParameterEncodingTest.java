package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import com.mapmeet.api.global.paging.PagingProbeController;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.DelegatingWebMvcConfiguration;

/**
 * 쿼리 파라미터의 글자를 해석하는 것은 톰캣이라 MockMvc로는 재현되지 않는다. DB와 앱 전체 없이 톰캣과 Spring MVC만 띄워 실제 HTTP로
 * 확인한다
 */
class InvalidParameterEncodingTest {

	private final Tomcat tomcat = new Tomcat();

	@BeforeEach
	void startServer(@TempDir Path baseDir) throws Exception {
		AnnotationConfigWebApplicationContext application = new AnnotationConfigWebApplicationContext();
		application.register(DelegatingWebMvcConfiguration.class, GlobalExceptionHandler.class,
				PagingProbeController.class);

		this.tomcat.setBaseDir(baseDir.toString());
		this.tomcat.setPort(0);
		Context context = this.tomcat.addContext("", null);
		Tomcat.addServlet(context, "mvc", new DispatcherServlet(application));
		context.addServletMappingDecoded("/", "mvc");
		this.tomcat.start();
	}

	@AfterEach
	void stopServer() throws Exception {
		this.tomcat.stop();
		this.tomcat.destroy();
	}

	@Test
	void UTF_8로_읽을_수_없는_파라미터는_400_INVALID_REQUEST() throws Exception {
		// '카페'를 CP949로 인코딩한 값
		HttpResponse<String> response = get("/test/paging?keyword=%C4%AB%C6%E4");

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(response.body()).contains("\"code\":\"INVALID_REQUEST\"");
	}

	private HttpResponse<String> get(String pathAndQuery) throws Exception {
		URI uri = URI.create("http://localhost:" + this.tomcat.getConnector().getLocalPort() + pathAndQuery);

		try (HttpClient client = HttpClient.newHttpClient()) {
			return client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
		}
	}

}
