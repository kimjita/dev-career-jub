package com.devcareer.job.sync;

import com.devcareer.job.domain.Region;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 지역명("서울 &gt; 강남구", "경기 성남시 분당구")을 우리 지역(시도/시군구)으로 바꾼다.
 * 시군구를 못 찾으면 시도까지만 연결하고, 시도도 모르면(해외·전국) 비운다.
 */
class RegionResolver {

	/** 원천이 쓰는 시도 표기 → 우리 시도명. 광주·전남은 고용24 코드표에서 '전남광주'로 통합됐다. */
	private static final Map<String, String> SIDO_ALIASES = Map.ofEntries(
			Map.entry("서울", "서울"), Map.entry("부산", "부산"), Map.entry("대구", "대구"), Map.entry("인천", "인천"),
			Map.entry("대전", "대전"), Map.entry("울산", "울산"), Map.entry("세종", "세종"), Map.entry("경기", "경기"),
			Map.entry("강원", "강원"), Map.entry("충북", "충북"), Map.entry("충청북도", "충북"), Map.entry("충남", "충남"),
			Map.entry("충청남도", "충남"), Map.entry("전북", "전북"), Map.entry("전라북도", "전북"), Map.entry("경북", "경북"),
			Map.entry("경상북도", "경북"), Map.entry("경남", "경남"), Map.entry("경상남도", "경남"), Map.entry("제주", "제주"),
			Map.entry("전남광주", "전남광주"), Map.entry("전남", "전남광주"), Map.entry("전라남도", "전남광주"),
			Map.entry("광주", "전남광주"));

	private final Map<String, Region> sidoByName = new HashMap<>();
	private final Map<String, Region> sigunguByKey = new HashMap<>();
	private final Map<String, Region> byCode = new HashMap<>();

	RegionResolver(Collection<Region> regions) {
		for (Region region : regions) {
			byCode.put(region.getCode(), region);
			if (region.getParent() == null) {
				sidoByName.put(region.getName(), region);
			}
			else {
				sigunguByKey.put(region.getParent().getId() + "/" + region.getName(), region);
			}
		}
	}

	Optional<Region> byCode(String code) {
		return Optional.ofNullable(byCode.get(code));
	}

	Optional<Region> byName(String name) {
		if (name == null) {
			return Optional.empty();
		}
		// 근무지가 여럿이면 첫 번째만 쓴다
		String first = name.split(",")[0].replace('>', ' ').strip();
		List<String> tokens = List.of(first.split("\\s+"));
		Region sido = sido(tokens.getFirst());
		if (sido == null) {
			return Optional.empty();
		}
		// "성남시 분당구" → "성남시 분당구" 를 먼저, 없으면 "성남시"
		for (int end = tokens.size(); end > 1; end--) {
			Region found = sigunguByKey.get(sido.getId() + "/" + String.join(" ", tokens.subList(1, end)));
			if (found != null) {
				return Optional.of(found);
			}
		}
		return Optional.of(sido);
	}

	private Region sido(String token) {
		String name = SIDO_ALIASES.get(token);
		if (name == null) {
			// "서울특별시", "경기도", "제주특별자치도" 같은 정식 명칭
			name = SIDO_ALIASES.entrySet().stream()
					.filter(e -> token.startsWith(e.getKey()) && token.matches(".*(특별시|광역시|특별자치시|특별자치도|도)$"))
					.map(Map.Entry::getValue)
					.findFirst()
					.orElse(null);
		}
		return name == null ? null : sidoByName.get(name);
	}
}
