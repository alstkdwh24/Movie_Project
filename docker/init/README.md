# DB 초기화 SQL

MySQL 컨테이너가 **DB 볼륨을 처음 만들 때만** 이 폴더의 파일을 이름 순서대로 실행합니다.

| 파일 | 내용 |
|---|---|
| `01-schema.sql` | 테이블 구조(데이터 없음). 2026-11-21 변경 전 상태의 로컬 DB에서 `mysqldump --no-data --skip-comments`로 뽑았다 |
| `02-migrations.sh` | `docs/sql`(컨테이너의 `/migrations`)의 날짜 이름 변경 SQL(`YYYYMMDD_*.sql`)을 이름 순서로 적용 |

- 변경 SQL을 이 폴더에 복사하지 않습니다. `docs/sql`에 새 날짜 파일을 추가하면 새 DB를 만들 때 자동으로 함께 적용됩니다.
- `01-schema.sql`을 다시 뽑을 때 로컬 DB에 이미 변경 SQL이 적용돼 있다면, 같은 변경이 두 번 실행되어 실패하므로 해당 날짜 파일이 반영된 시점을 이 표에 적어 둡니다.
- 회원·결제 같은 개인정보는 넣지 않습니다. 시연용 영화·지점 데이터가 필요하면 `03-seed.sql`로 따로 둡니다.

## 이미 만들어진 DB에 넣을 때 (서버)

볼륨이 이미 있으면 위 파일이 자동으로 실행되지 않습니다. 빈 DB에 한 번 직접 넣습니다.
```bash
docker compose exec -T db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot "$MYSQL_DATABASE"' < docker/init/01-schema.sql
for f in docs/sql/2*_*.sql; do echo "$f"; docker compose exec -T db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot "$MYSQL_DATABASE"' < "$f" > /dev/null || break; done
docker compose restart app
```
