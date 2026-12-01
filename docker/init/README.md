# DB 초기화 SQL

MySQL 컨테이너가 **DB 볼륨을 처음 만들 때만** 이 폴더의 `*.sql`을 이름 순서대로 실행합니다.

1. `01-schema.sql`: 테이블 구조. 로컬 MySQL에서 데이터 없이 구조만 뽑습니다.
   ```powershell
   mysqldump -u root -p --no-data movie > docker/init/01-schema.sql
   ```
2. `02-seed.sql`: 시연용 영화·지점·상영시간 데이터(회원·결제 같은 개인정보는 넣지 않습니다).
3. `docs/sql`의 변경 SQL은 이미 01-schema에 반영된 상태로 뽑았다면 다시 넣지 않습니다.

SQL을 바꾼 뒤 처음부터 다시 만들려면 DB 볼륨을 지워야 하므로, 데이터가 없는 개발 환경에서만 합니다.
