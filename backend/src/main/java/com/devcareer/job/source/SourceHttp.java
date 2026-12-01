package com.devcareer.job.source;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** 소스 클라이언트 공용 HTTP 호출. 예외에 URL(인증키 포함)이 섞여 나가지 않게 감싼다. */
public final class SourceHttp {

	private SourceHttp() {
	}

	public static RestClient client(RestClient.Builder builder) {
		HttpClient http = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(5))
				.followRedirects(HttpClient.Redirect.NEVER)
				.build();
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
		factory.setReadTimeout(Duration.ofSeconds(20));
		return builder.requestFactory(factory).build();
	}

	public static String get(RestClient client, URI uri, String accept, String label) {
		try {
			return client.get().uri(uri).header("Accept", accept).exchange((request, response) -> {
				if (!response.getStatusCode().is2xxSuccessful()) {
					throw new JobSourceException(label + " HTTP " + response.getStatusCode().value());
				}
				return new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
			});
		}
		catch (RestClientResponseException e) {
			throw new JobSourceException(label + " HTTP " + e.getStatusCode().value());
		}
		catch (RestClientException e) {
			Throwable cause = e.getMostSpecificCause();
			throw new JobSourceException(label + " 호출 실패: " + cause.getClass().getSimpleName());
		}
	}
}
