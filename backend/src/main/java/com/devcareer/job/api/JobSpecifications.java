package com.devcareer.job.api;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobPosting;
import com.devcareer.job.domain.JobStatus;
import com.devcareer.job.domain.TechStack;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;

final class JobSpecifications {

	private JobSpecifications() {
	}

	/** 진행 중(OPEN) 공고 중 모든 조건을 만족하는 것. */
	static Specification<JobPosting> search(JobSearchCondition condition) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("status"), JobStatus.OPEN));
			if (condition.keyword() != null) {
				// lower() 를 씌우면 pg_trgm 인덱스를 못 타므로 ilike 를 그대로 쓴다
				HibernateCriteriaBuilder hcb = (HibernateCriteriaBuilder) cb;
				String pattern = "%" + escapeLike(condition.keyword()) + "%";
				predicates.add(cb.or(hcb.ilike(root.get("title"), pattern, '\\'),
						hcb.ilike(root.get("companyName"), pattern, '\\')));
			}
			if (condition.jobCategory() != null) {
				predicates.add(cb.equal(root.join("jobCategory", JoinType.INNER).get("code"), condition.jobCategory()));
			}
			if (condition.careerType() != null) {
				// 신입·경력 검색에는 경력 무관(ANY) 공고도 포함한다
				predicates.add(condition.careerType() == CareerType.ANY
						? cb.equal(root.get("careerType"), CareerType.ANY)
						: root.get("careerType").in(condition.careerType(), CareerType.ANY));
			}
			if (condition.region() != null) {
				// 시도 코드면 하위 시군구까지
				Join<Object, Object> region = root.join("region", JoinType.INNER);
				Join<Object, Object> parent = region.join("parent", JoinType.LEFT);
				predicates.add(cb.or(cb.equal(region.get("code"), condition.region()),
						cb.equal(parent.get("code"), condition.region())));
			}
			for (String tech : condition.techStacks()) {
				Subquery<Integer> exists = query.subquery(Integer.class);
				Root<JobPosting> posting = exists.correlate(root);
				Join<JobPosting, TechStack> stack = posting.join("techStacks");
				exists.select(cb.literal(1)).where(cb.equal(cb.lower(stack.get("name")), tech.toLowerCase()));
				predicates.add(cb.exists(exists));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

	static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
