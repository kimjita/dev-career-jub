package com.devcareer.job.api;

import com.devcareer.job.api.ApiModels.CodeName;
import com.devcareer.job.api.ApiModels.Filters;
import com.devcareer.job.api.ApiModels.JobDetail;
import com.devcareer.job.api.ApiModels.JobPage;
import com.devcareer.job.api.ApiModels.JobSummary;
import com.devcareer.job.api.ApiModels.RegionNode;
import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobCategory;
import com.devcareer.job.domain.JobCategoryRepository;
import com.devcareer.job.domain.JobPosting;
import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.Region;
import com.devcareer.job.domain.RegionRepository;
import com.devcareer.job.domain.TechStack;
import com.devcareer.job.domain.TechStackRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class JobQueryService {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	private final JobPostingRepository postings;
	private final JobCategoryRepository categories;
	private final RegionRepository regions;
	private final TechStackRepository techStacks;

	private final boolean demo;

	JobQueryService(JobPostingRepository postings, JobCategoryRepository categories, RegionRepository regions,
			TechStackRepository techStacks, @Value("${app.demo.enabled:false}") boolean demo) {
		this.demo = demo;
		this.postings = postings;
		this.categories = categories;
		this.regions = regions;
		this.techStacks = techStacks;
	}

	public JobPage search(JobSearchCondition condition, int page, int size, JobSort sort) {
		Page<JobPosting> result = postings.findAll(JobSpecifications.search(condition),
				PageRequest.of(page, size, sort.toSort()));
		return new JobPage(result.map(this::summary).getContent(), page, size, result.getTotalElements(),
				result.getTotalPages());
	}

	public Optional<JobDetail> find(long id) {
		return postings.findDetailById(id).map(p -> {
			JobSummary s = summary(p);
			return new JobDetail(s.id(), s.source(), s.title(), s.companyName(), s.jobCategory(), s.region(),
					s.careerType(), s.careerMinYears(), s.careerMaxYears(), s.techStacks(), s.postedAt(), s.closesAt(),
					p.getEmploymentType(), p.getEducation(), p.getSalaryText(), p.getDescription(), p.getSourceUrl(),
					p.getStatus());
		});
	}

	public Filters filters() {
		List<CodeName> jobCategories = categories.findAll(Sort.by("sortOrder")).stream()
				.map(c -> new CodeName(c.getCode(), c.getName()))
				.toList();
		List<Region> all = regions.findAll(Sort.by("code"));
		Map<Long, List<CodeName>> children = all.stream()
				.filter(r -> r.getParent() != null)
				.collect(Collectors.groupingBy(r -> r.getParent().getId(),
						Collectors.mapping(r -> new CodeName(r.getCode(), r.getName()), Collectors.toList())));
		List<RegionNode> tree = all.stream()
				.filter(r -> r.getParent() == null)
				.map(r -> new RegionNode(r.getCode(), r.getName(), children.getOrDefault(r.getId(), List.of())))
				.toList();
		List<String> stacks = techStacks.findAll(Sort.by("id")).stream().map(TechStack::getName).toList();
		return new Filters(jobCategories, tree, List.of(CareerType.values()), stacks, demo);
	}

	private JobSummary summary(JobPosting p) {
		JobCategory category = p.getJobCategory();
		Region region = p.getRegion();
		String regionName = region == null ? null
				: region.getParent() == null ? region.getName() : region.getParent().getName() + " " + region.getName();
		return new JobSummary(p.getId(), p.getSource(), p.getTitle(), p.getCompanyName(),
				category == null ? null : new CodeName(category.getCode(), category.getName()),
				region == null ? null : new CodeName(region.getCode(), regionName), p.getCareerType(),
				p.getCareerMinYears(), p.getCareerMaxYears(),
				p.getTechStacks().stream().sorted(Comparator.comparing(TechStack::getId)).map(TechStack::getName).toList(),
				time(p.getPostedAt()), time(p.getClosesAt()));
	}

	private static OffsetDateTime time(Instant instant) {
		return instant == null ? null : instant.atZone(SEOUL).toOffsetDateTime();
	}
}
