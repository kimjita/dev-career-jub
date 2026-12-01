-- 가상(데모) 공고 표시. 원천 식별자(source_id)는 외부 값이라 삭제 기준으로 쓰지 않는다.
alter table job_posting add column demo boolean not null default false;
create index idx_job_posting_demo on job_posting (id) where demo;
