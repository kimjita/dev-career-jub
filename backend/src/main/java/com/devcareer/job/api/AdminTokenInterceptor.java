package com.devcareer.job.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 관리 API 를 환경변수 토큰으로 보호한다. 토큰을 설정하지 않으면 모두 거부한다. */
@Component
class AdminTokenInterceptor implements HandlerInterceptor, WebMvcConfigurer {

	static final String HEADER = "X-Admin-Token";

	private final byte[] token;

	AdminTokenInterceptor(@Value("${app.admin.token:}") String token) {
		this.token = token.strip().getBytes(StandardCharsets.UTF_8);
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this).addPathPatterns("/api/v1/admin/**");
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String given = request.getHeader(HEADER);
		if (token.length == 0 || given == null
				|| !MessageDigest.isEqual(token, given.getBytes(StandardCharsets.UTF_8))) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "관리자 토큰이 없거나 올바르지 않습니다.");
		}
		return true;
	}
}
