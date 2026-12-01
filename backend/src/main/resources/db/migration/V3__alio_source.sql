-- 공공기관 채용정보(ALIO)는 직무를 NCS 대분류로만 준다. 세부 직무를 알 수 없어 별도 분류로 둔다.
insert into job_category (code, name, sort_order) values ('IT', '정보통신', 130);

insert into source_code_mapping (source, kind, source_code, target_id)
select 'ALIO', 'JOB_CATEGORY', 'R600020', id from job_category where code = 'IT';
