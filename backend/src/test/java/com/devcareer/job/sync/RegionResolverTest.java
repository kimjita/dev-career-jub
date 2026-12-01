package com.devcareer.job.sync;

import static org.assertj.core.api.Assertions.assertThat;

import com.devcareer.job.TestcontainersConfiguration;
import com.devcareer.job.domain.Region;
import com.devcareer.job.domain.RegionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** 시드된 지역 데이터로 확인한다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = { "app.sync.enabled=false", "app.sources.saramin.api-key=", "app.sources.work24.api-key=" })
@Transactional
class RegionResolverTest {

	@Autowired
	RegionRepository regions;

	@Test
	void resolvesSourceRegionNames() {
		RegionResolver resolver = new RegionResolver(regions.findAll());

		assertThat(resolver.byName("경기 > 성남시 분당구").map(Region::getCode)).contains("41135");
		assertThat(resolver.byName("서울 > 강남구,서울 > 서초구").map(Region::getName)).contains("강남구");
		assertThat(resolver.byName("서울 > 서울전체").map(Region::getCode)).contains("11000");
		assertThat(resolver.byName("광주 > 광산구").map(Region::getCode)).contains("12330");
		assertThat(resolver.byName("서울특별시 마포구").map(Region::getName)).contains("마포구");
		assertThat(resolver.byName("세종특별자치시").map(Region::getCode)).contains("36110");
		assertThat(resolver.byName("전국")).isEmpty();
		assertThat(resolver.byName("일본 > 도쿄")).isEmpty();
		assertThat(resolver.byName(null)).isEmpty();
	}
}
