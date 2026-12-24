CREATE TABLE imported_stylesheet (
    id         CHAR(64)    NOT NULL PRIMARY KEY COMMENT '내용의 SHA-256',
    content    MEDIUMTEXT  NOT NULL,
    created_at DATETIME(6) NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '가져온 글의 디자인(CSS). 원본 사이트가 바뀌어도 글 모양이 유지되도록 보관한다';

ALTER TABLE post
    ADD COLUMN source_url VARCHAR(1000) CHARACTER SET ascii NULL COMMENT '외부에서 가져온 글의 원문 주소' AFTER thumbnail_url,
    ADD COLUMN stylesheet_id CHAR(64) NULL COMMENT '가져온 글에 적용할 CSS' AFTER source_url,
    ADD CONSTRAINT fk_post_stylesheet FOREIGN KEY (stylesheet_id) REFERENCES imported_stylesheet (id);

-- 가져온 글을 직원이 지워도 다음 수집 때 다시 들어오지 않도록 주소를 따로 남긴다.
CREATE TABLE imported_article (
    source_url  VARCHAR(1000) CHARACTER SET ascii NOT NULL PRIMARY KEY,
    imported_at DATETIME(6) NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '가져온 적이 있는 외부 글';
