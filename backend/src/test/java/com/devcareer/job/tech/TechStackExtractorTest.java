package com.devcareer.job.tech;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TechStackExtractorTest {

	private final TechStackExtractor extractor = new TechStackExtractor(Map.ofEntries(
			Map.entry("Java", List.of("java", "자바")),
			Map.entry("JavaScript", List.of("javascript", "자바스크립트")),
			Map.entry("Spring", List.of("spring", "스프링")),
			Map.entry("Spring Boot", List.of("spring boot", "springboot", "스프링부트")),
			Map.entry("React", List.of("react", "리액트")),
			Map.entry("React Native", List.of("react native", "리액트 네이티브")),
			Map.entry("C", List.of("c언어")),
			Map.entry("C++", List.of("c++")),
			Map.entry("C#", List.of("c#")),
			Map.entry(".NET", List.of(".net", "asp.net")),
			Map.entry("Node.js", List.of("node.js", "nodejs")),
			Map.entry("Go", List.of("golang", "go언어"))));

	@Test
	void matchesAliasesIgnoringCaseAndKoreanParticles() {
		assertThat(extractor.extract("JAVA와 스프링부트를 다루는 분, 리액트 우대"))
				.containsExactlyInAnyOrder("Java", "Spring Boot", "React");
	}

	@Test
	void longerAliasWins() {
		assertThat(extractor.extract("자바스크립트, React Native, SpringBoot"))
				.containsExactlyInAnyOrder("JavaScript", "React Native", "Spring Boot");
		assertThat(extractor.extract("Java / JavaScript")).containsExactlyInAnyOrder("Java", "JavaScript");
	}

	@Test
	void respectsAsciiBoundaries() {
		assertThat(extractor.extract("reactive programming, springfield, javac, going to go", "mycompany.network"))
				.isEmpty();
	}

	@Test
	void handlesSymbolNames() {
		assertThat(extractor.extract("C++, C#, ASP.NET, Node.js 개발(C언어 포함)"))
				.containsExactlyInAnyOrder("C++", "C#", ".NET", "Node.js", "C");
	}

	@Test
	void mergesTextsAndIgnoresNull() {
		assertThat(extractor.extract("Java", null, "", "java, golang")).containsExactly("Java", "Go");
	}
}
