-- 예약·결제 테스트용 H2(MySQL 모드) 스키마. 운영 MySQL에는 docs/sql/의 마이그레이션을 순서대로 적용한 것과 같은 제약을 둔다.
-- H2는 STORED 키워드가 없어 GENERATED ALWAYS AS만 쓴다(값은 같게 계산된다).
create table reservation_contents (
  reservation_number int auto_increment primary key,
  movie_title varchar(100), movie_place varchar(100), movie_time varchar(50),
  movie_Seat varchar(100), username varchar(50), reservation_price varchar(20), paymentId varchar(100),
  status varchar(20) not null default 'PENDING',
  reserved_at datetime not null default current_timestamp,
  status_changed_at datetime,
  active_seat varchar(100) generated always as (
    case when status in ('PENDING', 'EXPIRING', 'PAID', 'CANCELLING', 'REFUND_FAILED') then movie_Seat end),
  constraint uq_reservation_active_seat unique (movie_title, movie_place, movie_time, active_seat),
  constraint uq_reservation_paymentId unique (paymentId)
);

create table movie_payment (
  username varchar(50), movie_title varchar(100), movie_time varchar(50), movie_place varchar(100),
  paymentId varchar(100), reservation_price varchar(20), movie_Seat varchar(100), payment_time datetime,
  status varchar(20) not null default 'PAID',
  cancelled_at datetime,
  constraint uq_movie_payment_paymentId unique (paymentId)
);

create table payment_refund (
  paymentId varchar(100) not null primary key,
  status varchar(20) not null,
  reason varchar(200),
  updated_at datetime not null default current_timestamp
);
