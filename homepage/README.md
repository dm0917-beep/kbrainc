# K·BRAIN 홈페이지 서버

홈페이지의 DB와 API입니다. 공개용 API는 홈페이지 화면이, 관리용 API는 BMS 서버가 사용합니다.
Java 21, Spring Boot 4.1, MariaDB를 씁니다.

## 실행

```bash
docker run -d --name homepage-db -p 3306:3306 \
  -e MARIADB_DATABASE=homepage -e MARIADB_USER=homepage \
  -e MARIADB_PASSWORD=local -e MARIADB_RANDOM_ROOT_PASSWORD=1 mariadb:11.4

export HOMEPAGE_DB_PASSWORD=local
export HOMEPAGE_ADMIN_API_KEY="$(openssl rand -hex 32)"
mvn spring-boot:run
```

테이블은 시작할 때 Flyway가 만듭니다. 구조를 바꿀 때는 `src/main/resources/db/migration`에 새 파일을 추가하고,
이미 적용한 파일은 고치지 않습니다. 테스트(`mvn test`)는 Docker로 MariaDB를 띄워 실행합니다.

| 환경 변수 | 뜻 | 기본값 |
| --- | --- | --- |
| `HOMEPAGE_DB_URL` | DB 주소 | `jdbc:mariadb://localhost:3306/homepage` |
| `HOMEPAGE_DB_USER` | DB 계정 | `homepage` |
| `HOMEPAGE_DB_PASSWORD` | DB 비밀번호 | 없음 |
| `HOMEPAGE_ADMIN_API_KEY` | BMS와 공유하는 키. 32자 이상, 필수 | 없음 |
| `HOMEPAGE_INQUIRY_RETENTION_DAYS` | 문의 보관 일수. 지난 문의는 매일 03:30에 삭제. 0이면 삭제하지 않음 | `0` |

비밀번호와 키는 저장소에 넣지 않습니다.

## 공개용 API: `/api/public`

| 요청 | 내용 |
| --- | --- |
| `GET /posts?category=&keyword=&page=&size=` | 소식 목록 |
| `GET /posts/{id}` | 소식 상세 |
| `GET /references?featured=&category=` | 수행실적. `featured=true`는 메인 대표 사례 |
| `GET /clients` | 주요 고객사 |
| `GET /histories` | 걸어온길 |
| `GET /site-info` | 주소, 연락처, 회사소개서 |
| `GET /policies/{PRIVACY\|EMAIL_REFUSAL}` | 오늘 시행 중인 약관 |
| `POST /inquiries` | 문의 접수 |

## 관리용 API: `/api/admin`

BMS 서버는 모든 요청에 아래 헤더를 보냅니다. 키가 브라우저로 나가지 않도록 BMS 화면이 아니라 BMS 서버에서 호출해야 합니다.
운영에서는 `/api/admin`을 내부망에서만 열어야 합니다.

| 헤더 | 값 |
| --- | --- |
| `X-Api-Key` | `HOMEPAGE_ADMIN_API_KEY`와 같은 값 |
| `X-Actor-Id` | 로그인한 직원의 BMS 사용자 ID |
| `X-Actor-Roles` | `AUTHOR`, `PUBLISHER`, `INQUIRY` 중 해당하는 것을 쉼표로 연결 |

| 요청 | 내용 | 역할 |
| --- | --- | --- |
| `GET /posts`, `GET /posts/{id}` | 소식 조회 | AUTHOR, PUBLISHER |
| `POST /posts`, `PUT /posts/{id}`, `DELETE /posts/{id}` | 소식 작성, 수정, 삭제. AUTHOR는 초안만 | AUTHOR, PUBLISHER |
| `POST /posts/{id}/publish` | 게시. `publishAt`에 미래 시각을 넣으면 예약 | PUBLISHER |
| `POST /posts/{id}/hide` | 게시 내리기 | PUBLISHER |
| `/references`, `/clients`, `/histories` | `GET` 조회 | AUTHOR, PUBLISHER |
| `/references`, `/clients`, `/histories` | `POST`, `PUT /{id}`, `DELETE /{id}` | PUBLISHER |
| `GET /site-info`, `GET /policies?type=` | 기본 정보와 약관 이력 조회 | AUTHOR, PUBLISHER |
| `PUT /site-info`, `POST /policies` | 기본 정보 수정, 새 약관 추가 | PUBLISHER |
| `GET /inquiries` | 문의 목록. 이름과 연락처는 빠짐 | INQUIRY |
| `GET /inquiries/{id}`, `PUT`, `DELETE` | 문의 열람, 처리, 삭제. 모두 기록이 남음 | INQUIRY |
| `GET /inquiries/{id}/access-logs` | 문의 열람 기록 | INQUIRY |

소식과 문의를 수정할 때는 조회한 `version`을 함께 보냅니다. 그사이 다른 사람이 수정했으면 409로 거절합니다.
시각은 UTC(`2026-12-23T10:00:00Z`)로 주고받습니다.
