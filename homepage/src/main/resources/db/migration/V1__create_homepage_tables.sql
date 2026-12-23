-- 시각은 모두 UTC로 저장한다.

CREATE TABLE post (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category      VARCHAR(20)  NOT NULL COMMENT 'NEWS, NOTICE, INSIGHT, STORY, NEWSLETTER',
    title         VARCHAR(200) NOT NULL,
    summary       VARCHAR(500) NULL,
    body_html     MEDIUMTEXT   NOT NULL,
    thumbnail_url VARCHAR(500) NULL,
    status        VARCHAR(20)  NOT NULL COMMENT 'DRAFT, PUBLISHED, HIDDEN',
    pinned        BOOLEAN      NOT NULL DEFAULT FALSE,
    published_at  DATETIME(6)  NULL COMMENT '미래 시각이면 예약 게시',
    created_by    VARCHAR(100) NOT NULL COMMENT 'BMS 사용자 ID',
    updated_by    VARCHAR(100) NOT NULL COMMENT 'BMS 사용자 ID',
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    version       BIGINT       NOT NULL,
    INDEX ix_post_public (status, category, published_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '소식';

CREATE TABLE inquiry (
    id         BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    type       VARCHAR(20)   NOT NULL COMMENT 'PARTNERSHIP(제휴), ADOPTION(도입)',
    company    VARCHAR(100)  NOT NULL,
    name       VARCHAR(50)   NOT NULL,
    email      VARCHAR(254)  NOT NULL,
    phone      VARCHAR(30)   NULL,
    message    TEXT          NOT NULL,
    policy_id  BIGINT        NULL COMMENT '동의한 개인정보처리방침',
    consent_at DATETIME(6)   NOT NULL,
    status     VARCHAR(20)   NOT NULL COMMENT 'NEW, IN_PROGRESS, DONE',
    assignee   VARCHAR(100)  NULL COMMENT 'BMS 사용자 ID',
    memo       VARCHAR(2000) NULL,
    created_at DATETIME(6)   NOT NULL,
    updated_at DATETIME(6)   NOT NULL,
    version    BIGINT        NOT NULL,
    INDEX ix_inquiry_status (status, created_at),
    INDEX ix_inquiry_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '문의';

-- 문의가 삭제된 뒤에도 기록은 남아야 하므로 외래 키를 두지 않는다.
CREATE TABLE inquiry_access_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    inquiry_id BIGINT       NOT NULL,
    actor      VARCHAR(100) NOT NULL COMMENT 'BMS 사용자 ID',
    action     VARCHAR(20)  NOT NULL COMMENT 'VIEW, UPDATE, DELETE',
    created_at DATETIME(6)  NOT NULL,
    INDEX ix_inquiry_access_log (inquiry_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '문의 열람 기록';

CREATE TABLE project_reference (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    client_name VARCHAR(100) NOT NULL,
    category    VARCHAR(50)  NOT NULL,
    start_year  SMALLINT     NOT NULL,
    end_year    SMALLINT     NULL COMMENT '진행 중이면 NULL',
    image_url   VARCHAR(500) NULL,
    featured    BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '메인 대표 사례',
    visible     BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order  INT          NOT NULL DEFAULT 0
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '수행실적';

CREATE TABLE client (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    logo_url   VARCHAR(500) NOT NULL,
    visible    BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order INT          NOT NULL DEFAULT 0
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '주요 고객사';

CREATE TABLE company_history (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    history_year  SMALLINT     NOT NULL,
    history_month TINYINT      NULL,
    content       VARCHAR(500) NOT NULL,
    sort_order    INT          NOT NULL DEFAULT 0
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '걸어온길';

CREATE TABLE site_info (
    id           TINYINT      NOT NULL PRIMARY KEY COMMENT '항상 1',
    address      VARCHAR(300) NULL,
    phone        VARCHAR(30)  NULL,
    email        VARCHAR(254) NULL,
    brochure_url VARCHAR(500) NULL COMMENT '회사소개서 파일',
    CONSTRAINT ck_site_info_single CHECK (id = 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '기본 정보';

INSERT INTO site_info (id) VALUES (1);

CREATE TABLE policy (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    type           VARCHAR(20)  NOT NULL COMMENT 'PRIVACY, EMAIL_REFUSAL',
    body_html      MEDIUMTEXT   NOT NULL,
    effective_date DATE         NOT NULL,
    created_by     VARCHAR(100) NOT NULL COMMENT 'BMS 사용자 ID',
    created_at     DATETIME(6)  NOT NULL,
    CONSTRAINT uq_policy UNIQUE (type, effective_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '약관. 수정하지 않고 새 시행일로 추가한다';
