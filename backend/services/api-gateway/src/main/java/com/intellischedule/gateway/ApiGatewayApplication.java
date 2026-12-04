package com.intellischedule.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;

@SpringBootApplication
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

	/**
	 * Force HTTP/1.1 when proxying to downstream services (such as FastAPI/Uvicorn)
	 * so Java's HttpClient does not send h2c Upgrade headers that Uvicorn rejects.
	 */
	@Bean
	public ClientHttpRequestFactory gatewayClientHttpRequestFactory() {
		HttpClient httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.build();
		return new JdkClientHttpRequestFactory(httpClient);
	}
}
