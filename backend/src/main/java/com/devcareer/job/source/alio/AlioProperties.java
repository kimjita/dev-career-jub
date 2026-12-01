package com.devcareer.job.source.alio;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.sources.alio")
public record AlioProperties(String apiKey, String baseUrl, int maxPages, int pageSize) {

	@Override
	public String toString() {
		return "AlioProperties[baseUrl=" + baseUrl + ", maxPages=" + maxPages + ", pageSize=" + pageSize + "]";
	}
}
