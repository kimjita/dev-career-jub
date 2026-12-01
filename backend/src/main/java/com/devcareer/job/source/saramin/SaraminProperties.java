package com.devcareer.job.source.saramin;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.sources.saramin")
public record SaraminProperties(String apiKey, String baseUrl, int maxPages, int pageSize) {

	@Override
	public String toString() {
		return "SaraminProperties[baseUrl=" + baseUrl + ", maxPages=" + maxPages + ", pageSize=" + pageSize + "]";
	}
}
