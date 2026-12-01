-- MySQL 컨테이너 테스트용: docs/sql 마이그레이션을 적용하기 "전" 운영 테이블 모양(저장소에 원본 DDL이 없어 매퍼가 쓰는 컬럼으로 맞춤).
-- 이 위에 docs/sql/20261121_reservation_status.sql → 20261201_reservation_cancel.sql을 순서대로 실행해 마이그레이션 자체도 확인한다.
create table reservation_contents (
  reservation_number int auto_increment primary key,
  movie_title varchar(100), movie_place varchar(100), movie_time varchar(50),
  movie_Seat varchar(100), username varchar(50), reservation_price varchar(20), paymentId varchar(100),
  constraint uq_reservation_seat unique (movie_title, movie_place, movie_time, movie_Seat)
);

create table movie_payment (
  username varchar(50), movie_title varchar(100), movie_time varchar(50), movie_place varchar(100),
  paymentId varchar(100), reservation_price varchar(20), movie_Seat varchar(100), payment_time datetime
);
