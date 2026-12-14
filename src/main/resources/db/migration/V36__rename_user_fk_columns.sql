-- 사용자 FK 컬럼 이름을 다른 테이블과 같은 {접두사}_user 로 맞춘다.
-- (ub_user, r_user, rs_user, rl_user, us_user, ss_user, sdv_user, s_user 와 달리 두 테이블만 달랐다)
--   refreshtoken_tb.rt_user_id → rt_user   (접두사 뒤 밑줄 금지 규칙 — V20 참고)
--   readinggoal_tb.rg_userid   → rg_user
-- 유니크 키 이름도 다른 테이블(uk_userbook_user_book 등)처럼 uk_ 로 맞춘다.
--
-- CHANGE COLUMN 은 이름만 바꾼다 — 행 데이터·FK(fk_refreshtoken_user, fk_readinggoal_user ON DELETE CASCADE)·
-- 인덱스는 새 이름을 그대로 따라간다. 유니크 키는 FK가 쓰는 인덱스라 새 키를 먼저 만들고 옛 키를 지운다.
--
-- 이 마이그레이션 뒤에는 옛 이름을 쓰는 이전 버전 서버가 기동하지 못한다(ddl-auto: validate).
-- 이전 버전으로 되돌릴 때는 아래를 먼저 실행한다:
--   ALTER TABLE refreshtoken_tb CHANGE COLUMN rt_user rt_user_id BIGINT NOT NULL;
--   ALTER TABLE readinggoal_tb CHANGE COLUMN rg_user rg_userid BIGINT NOT NULL;
--   ALTER TABLE readinggoal_tb ADD UNIQUE KEY uq_readinggoal_user_year (rg_userid, rg_year), DROP INDEX uk_readinggoal_user_year;
--   DELETE FROM flyway_schema_history WHERE version = '36';

ALTER TABLE refreshtoken_tb
    CHANGE COLUMN rt_user_id rt_user BIGINT NOT NULL COMMENT '사용자 FK (user_tb.u_id)';

ALTER TABLE readinggoal_tb
    CHANGE COLUMN rg_userid rg_user BIGINT NOT NULL COMMENT '사용자 FK (user_tb.u_id)';

ALTER TABLE readinggoal_tb
    ADD UNIQUE KEY uk_readinggoal_user_year (rg_user, rg_year),
    DROP INDEX uq_readinggoal_user_year;
