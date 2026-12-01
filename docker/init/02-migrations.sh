#!/bin/bash
# MySQL 컨테이너가 DB를 처음 만들 때만 실행된다(01-schema.sql 다음).
# docs/sql(/migrations)의 날짜 이름 변경 SQL(YYYYMMDD_*.sql)을 이름 순서로 적용한다.
# reservation_seat_unique.sql처럼 날짜가 없는 파일은 01-schema.sql에 이미 반영된 것이라 건너뛴다.
# Windows·클라우드에 붙인 파일은 실행 권한이 있어 entrypoint가 source가 아니라 따로 실행하므로
# entrypoint 함수(docker_process_sql) 대신 mysql을 직접 부른다. 비밀번호는 명령 인자가 아니라 MYSQL_PWD로 넘긴다.
set -euo pipefail
for f in /migrations/[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]_*.sql; do
    [ -e "$f" ] || continue
    echo "migration: $f"
    MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket -uroot --database="$MYSQL_DATABASE" < "$f" > /dev/null
done
