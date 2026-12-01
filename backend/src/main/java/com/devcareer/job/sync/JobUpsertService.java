package com.devcareer.job.sync;

import com.devcareer.job.domain.JobCategory;
import com.devcareer.job.domain.JobCategoryRepository;
import com.devcareer.job.domain.JobPosting;
import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.domain.JobStatus;
import com.devcareer.job.domain.MappingKind;
import com.devcareer.job.domain.Region;
import com.devcareer.job.domain.RegionRepository;
import com.devcareer.job.domain.SourceCodeMapping;
import com.devcareer.job.domain.SourceCodeMappingRepository;
import com.devcareer.job.domain.TechStack;
import com.devcareer.job.domain.TechStackRepository;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.tech.TechStackExtractor;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정규화 공고를 (source, sourceId) 기준으로 넣거나 갱신한다. */
@Service
public class JobUpsertService {

	private final JobPostingRepository postings;
	private final JobCategoryRepository categories;
	private final RegionRepository regions;
	private final SourceCodeMappingRepository mappings;
	private final TechStackRepository techStacks;
	private final Clock clock;

	public JobUpsertService(JobPostingRepository postings, JobCategoryRepository categories, RegionRepository regions,
			SourceCodeMappingRepository mappings, TechStackRepository techStacks, Clock clock) {
		this.postings = postings;
		this.categories = categories;
		this.regions = regions;
		this.mappings = mappings;
		this.techStacks = techStacks;
		this.clock = clock;
	}

	public record Result(int inserted, int updated) {
	}

	@Transactional
	public Result upsert(List<NormalizedJobPosting> batch) {
		return save(batch, false);
	}

	/** 가상 공고를 데모 표시와 함께 저장한다. 같은 식별자의 실제 공고가 있으면 건드리지 않는다. */
	@Transactional
	public Result upsertDemo(List<NormalizedJobPosting> batch) {
		return save(batch, true);
	}

	private Result save(List<NormalizedJobPosting> batch, boolean demo) {
		// 기준 데이터는 작아서 배치마다 읽는다
		Map<String, TechStack> techByName = techStacks.findAll().stream()
				.collect(Collectors.toMap(TechStack::getName, Function.identity()));
		TechStackExtractor extractor = new TechStackExtractor(techByName.values().stream()
				.collect(Collectors.toMap(TechStack::getName, TechStack::getAliases)));
		RegionResolver regionResolver = new RegionResolver(regions.findAll());
		Map<Long, JobCategory> categoryById = categories.findAll().stream()
				.collect(Collectors.toMap(JobCategory::getId, Function.identity()));

		int inserted = 0;
		int updated = 0;
		Instant now = clock.instant();
		for (NormalizedJobPosting source : batch) {
			JobPosting posting = postings.findBySourceAndSourceId(source.source(), source.sourceId()).orElse(null);
			boolean isNew = posting == null;
			if (isNew) {
				posting = new JobPosting(source.source(), source.sourceId(), now);
			}
			else if (demo && !posting.isDemo()) {
				continue;
			}
			// 실제 수집이 데모 공고와 같은 식별자를 받으면 실제 공고가 된다 (이전 가상 값은 이어받지 않는다)
			boolean replacesDemo = !demo && posting.isDemo();
			JobPosting previous = replacesDemo ? null : posting;
			// 상세를 생략한 재수집에서 본문·키워드·상세 전용 값이 지워지지 않게 한다
			String description = keep(source.description(), previous == null ? null : previous.getDescription());
			String keywords = keep(source.keywords(), previous == null ? null : previous.getSourceKeywords());
			String title = truncate(source.title(), 500);
			Region region = region(source, regionResolver);
			boolean expired = source.closesAt() != null && source.closesAt().isBefore(now);
			posting.apply(new JobPosting.Content(title, truncate(source.companyName(), 200),
					category(source, categoryById), region, source.careerType(), source.careerMinYears(),
					source.careerMaxYears(), truncate(keep(source.employmentType(), previous == null ? null : previous.getEmploymentType()), 100),
					truncate(source.education(), 100), truncate(source.salaryText(), 200), description, keywords,
					source.postedAt(), source.closesAt(), fit(source.sourceUrl(), 1000),
					source.active() && !expired ? JobStatus.OPEN : JobStatus.CLOSED), now);
			posting.replaceTechStacks(extractor.extract(title, keywords, description).stream()
					.map(techByName::get).toList());
			posting.markDemo(demo);
			postings.save(posting);
			if (isNew) {
				inserted++;
			}
			else {
				updated++;
			}
		}
		return new Result(inserted, updated);
	}

	private JobCategory category(NormalizedJobPosting source, Map<Long, JobCategory> byId) {
		if (source.categoryCodes().isEmpty()) {
			return null;
		}
		return mappings.findBySourceAndKindAndSourceCodeIn(source.source(), MappingKind.JOB_CATEGORY,
						source.categoryCodes())
				.stream()
				.map(mapping -> byId.get(mapping.getTargetId()))
				.min(Comparator.comparingInt(JobCategory::getSortOrder))
				.orElse(null);
	}

	/** 지역 매핑 테이블 → (고용24) 지역 코드 → 지역명 순으로 찾는다. */
	private Region region(NormalizedJobPosting source, RegionResolver resolver) {
		if (source.regionCode() != null) {
			Region mapped = mappings.findBySourceAndKindAndSourceCodeIn(source.source(), MappingKind.REGION,
							List.of(source.regionCode()))
					.stream()
					.map(SourceCodeMapping::getTargetId)
					.findFirst()
					.flatMap(regions::findById)
					.orElse(null);
			if (mapped != null) {
				return mapped;
			}
			if (source.source() == JobSource.WORK24) {
				Region byCode = resolver.byCode(source.regionCode()).orElse(null);
				if (byCode != null) {
					return byCode;
				}
			}
		}
		return resolver.byName(source.regionName()).orElse(null);
	}

	private static String keep(String incoming, String existing) {
		return incoming != null ? incoming : existing;
	}

	private static String truncate(String value, int max) {
		return value == null || value.length() <= max ? value : value.substring(0, max);
	}

	/** 잘리면 깨지는 값(URL)은 버린다. */
	private static String fit(String value, int max) {
		return value == null || value.length() <= max ? value : null;
	}
}
