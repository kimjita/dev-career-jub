package com.devcareer.job.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	static final String ADMIN_TOKEN = "adminToken";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI().info(new Info().title("dev-career-job API").version("v1"))
				.components(new Components().addSecuritySchemes(ADMIN_TOKEN,
						new SecurityScheme().type(SecurityScheme.Type.APIKEY)
								.in(SecurityScheme.In.HEADER)
								.name(AdminTokenInterceptor.HEADER)));
	}
}
