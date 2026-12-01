package com.devcareer.job.tech;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 사전(별칭) 기반 기술 스택 추출기.
 * <p>
 * 긴 별칭부터 찾고, 이미 매칭된 구간은 다시 쓰지 않는다. 그래서 "Spring Boot" 는 Spring 을,
 * "자바스크립트" 는 Java 를 추가로 만들지 않는다. 영문 별칭은 앞뒤가 영문·숫자면 매칭하지 않고,
 * 한글 별칭은 조사가 붙으므로 경계를 따지지 않는다.
 */
public class TechStackExtractor {

	private record Alias(String name, int length, Pattern pattern) {
	}

	private final List<Alias> aliases = new ArrayList<>();

	/** @param dictionary 표준 기술명 → 별칭 목록 */
	public TechStackExtractor(Map<String, ? extends Collection<String>> dictionary) {
		dictionary.forEach((name, values) -> values.forEach(
				value -> aliases.add(new Alias(name, value.length(), compile(value)))));
		aliases.sort(Comparator.comparingInt(Alias::length).reversed());
	}

	private static Pattern compile(String alias) {
		StringBuilder regex = new StringBuilder();
		if (isAsciiWord(alias.charAt(0)) || alias.charAt(0) == '.') {
			regex.append("(?<![A-Za-z0-9_])");
		}
		regex.append(Pattern.quote(alias));
		char last = alias.charAt(alias.length() - 1);
		if (isAsciiWord(last) || last == '+' || last == '#') {
			regex.append("(?![A-Za-z0-9_+#])");
		}
		return Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE);
	}

	private static boolean isAsciiWord(char c) {
		return c < 128 && Character.isLetterOrDigit(c);
	}

	public Set<String> extract(String... texts) {
		Set<String> found = new LinkedHashSet<>();
		for (String text : texts) {
			if (text == null || text.isBlank()) {
				continue;
			}
			BitSet used = new BitSet(text.length());
			for (Alias alias : aliases) {
				Matcher matcher = alias.pattern().matcher(text);
				while (matcher.find()) {
					int overlap = used.nextSetBit(matcher.start());
					if (overlap >= 0 && overlap < matcher.end()) {
						continue;
					}
					used.set(matcher.start(), matcher.end());
					found.add(alias.name());
				}
			}
		}
		return found;
	}
}
