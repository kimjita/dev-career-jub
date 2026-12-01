package com.devcareer.job.source.work24;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.sources.work24")
public record Work24Properties(String apiKey, String baseUrl, int maxPages, int pageSize, int maxDetailCalls,
		List<String> occupationCodes) {

	@Override
	public String toString() {
		return "Work24Properties[baseUrl=" + baseUrl + ", maxPages=" + maxPages + ", pageSize=" + pageSize + "]";
	}
}
