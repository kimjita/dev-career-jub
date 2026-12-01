package com.devcareer.job.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/** 수집된 공고 1건. (source, sourceId) 가 원천 식별자다. */
@Entity
public class JobPosting {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private JobSource source;

	@Column(updatable = false)
	private String sourceId;

	private String title;

	private String companyName;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "job_category_id")
	private JobCategory jobCategory;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "region_id")
	private Region region;

	@Enumerated(EnumType.STRING)
	private CareerType careerType;

	private Integer careerMinYears;

	private Integer careerMaxYears;

	private String employmentType;

	private String education;

	private String salaryText;

	@Column(columnDefinition = "text")
	private String description;

	@Column(columnDefinition = "text")
	private String sourceKeywords;

	private Instant postedAt;

	private Instant closesAt;

	private String sourceUrl;

	@Enumerated(EnumType.STRING)
	private JobStatus status;

	private Instant fetchedAt;

	@Column(updatable = false)
	private Instant createdAt;

	private Instant updatedAt;

	/** 데모 시더가 만든 가상 공고. 데모를 끄면 이 표시가 있는 공고만 지운다. */
	private boolean demo;

	@ManyToMany
	@BatchSize(size = 100)
	@JoinTable(name = "job_posting_tech_stack", joinColumns = @JoinColumn(name = "job_posting_id"),
			inverseJoinColumns = @JoinColumn(name = "tech_stack_id"))
	private Set<TechStack> techStacks = new LinkedHashSet<>();

	protected JobPosting() {
	}

	public JobPosting(JobSource source, String sourceId, Instant now) {
		this.source = source;
		this.sourceId = sourceId;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** 원천에서 다시 받은 내용으로 갱신한다. */
	public void apply(Content content, Instant now) {
		this.title = content.title();
		this.companyName = content.companyName();
		this.jobCategory = content.jobCategory();
		this.region = content.region();
		this.careerType = content.careerType();
		this.careerMinYears = content.careerMinYears();
		this.careerMaxYears = content.careerMaxYears();
		this.employmentType = content.employmentType();
		this.education = content.education();
		this.salaryText = content.salaryText();
		this.description = content.description();
		this.sourceKeywords = content.sourceKeywords();
		this.postedAt = content.postedAt();
		this.closesAt = content.closesAt();
		this.sourceUrl = content.sourceUrl();
		this.status = content.status();
		this.fetchedAt = now;
		this.updatedAt = now;
	}

	public void markDemo(boolean demo) {
		this.demo = demo;
	}

	public boolean isDemo() {
		return demo;
	}

	public void replaceTechStacks(Collection<TechStack> next) {
		techStacks.retainAll(next);
		techStacks.addAll(next);
	}

	public record Content(String title, String companyName, JobCategory jobCategory, Region region,
			CareerType careerType, Integer careerMinYears, Integer careerMaxYears, String employmentType,
			String education, String salaryText, String description, String sourceKeywords, Instant postedAt,
			Instant closesAt, String sourceUrl, JobStatus status) {
	}

	public Long getId() {
		return id;
	}

	public JobSource getSource() {
		return source;
	}

	public String getSourceId() {
		return sourceId;
	}

	public String getTitle() {
		return title;
	}

	public String getCompanyName() {
		return companyName;
	}

	public JobCategory getJobCategory() {
		return jobCategory;
	}

	public Region getRegion() {
		return region;
	}

	public CareerType getCareerType() {
		return careerType;
	}

	public Integer getCareerMinYears() {
		return careerMinYears;
	}

	public Integer getCareerMaxYears() {
		return careerMaxYears;
	}

	public String getEmploymentType() {
		return employmentType;
	}

	public String getEducation() {
		return education;
	}

	public String getSalaryText() {
		return salaryText;
	}

	public String getDescription() {
		return description;
	}

	public String getSourceKeywords() {
		return sourceKeywords;
	}

	public Instant getPostedAt() {
		return postedAt;
	}

	public Instant getClosesAt() {
		return closesAt;
	}

	public String getSourceUrl() {
		return sourceUrl;
	}

	public JobStatus getStatus() {
		return status;
	}

	public Instant getFetchedAt() {
		return fetchedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Set<TechStack> getTechStacks() {
		return techStacks;
	}
}
