-- 결제 후 취소·환불, 만료 작업 중복 실행 방지, 자동 환불 중복 방지
-- 새 버전 배포 "전에" 운영 MySQL에서 직접 실행한다. 행을 지우거나 값을 바꾸지 않는다(컬럼·인덱스·테이블만 더한다).
-- 이전 버전 코드와도 호환된다: 예전 코드는 status를 넣지 않고(기본 PENDING), 좌석 중복은 새 유니크 인덱스가 같은 방식으로 막는다.
--
-- 상태 값(reservation_contents.status)
--   PENDING       결제 전
--   EXPIRING      만료 작업이 처리 중(서버가 여러 대여도 한 대만 처리하도록 선점)
--   PAID          결제 완료
--   CANCELLING    고객 취소 요청을 받아 포트원 취소 중(중복 요청은 1번만 처리)
--   REFUND_FAILED 포트원 취소 실패. 고객이 다시 취소하거나 운영자가 처리
--   CANCELLED     취소·환불 완료. 좌석이 풀린다(active_seat = NULL)
--
-- ALTER TABLE ... STORED 생성 컬럼 추가는 테이블을 다시 만든다(COPY). 실행하는 동안 예약 쓰기가 막히므로 한산한 시간에 실행한다.

-- ============================================================
-- 0) 실행 전 확인(전부 SELECT)
-- ============================================================
SHOW CREATE TABLE reservation_contents;  -- movie_Seat 타입과 uq_reservation_seat 이름 확인. 아래 active_seat 타입을 movie_Seat과 같게 맞춘다
SHOW CREATE TABLE movie_payment;

SELECT COUNT(*) AS reservation_rows FROM reservation_contents;
SELECT COUNT(*) AS payment_rows FROM movie_payment;
SELECT status, COUNT(*) FROM reservation_contents GROUP BY status;                 -- 지금은 PENDING·PAID만 있어야 한다
SELECT MAX(CHAR_LENGTH(status)) AS max_status_len FROM reservation_contents;       -- 10 이하
SELECT MAX(CHAR_LENGTH(movie_Seat)) AS max_seat_len FROM reservation_contents;     -- active_seat 길이(100) 이하
SELECT COUNT(*) AS non_standard_seats FROM reservation_contents WHERE movie_Seat NOT REGEXP '^[A-Z]-[1-9][0-9]?$';  -- 0이어야 한다. 0이 아니면 새 코드가 저장하는 'A-1' 형식과 유니크가 비껴 같은 좌석이 두 번 팔릴 수 있으니 먼저 정리

-- 새 유니크 인덱스를 만들 수 있는지: 0행이어야 한다(기존 uq_reservation_seat이 있으면 항상 0행)
SELECT movie_title, movie_place, movie_time, movie_Seat, COUNT(*)
FROM reservation_contents
WHERE status IN ('PENDING', 'EXPIRING', 'PAID', 'CANCELLING', 'REFUND_FAILED')
GROUP BY movie_title, movie_place, movie_time, movie_Seat
HAVING COUNT(*) > 1
LIMIT 20;

-- payment_refund 테이블이 아직 없어야 한다(0행)
SELECT COUNT(*) FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'payment_refund';

-- ============================================================
-- 1) reservation_contents: 상태 길이 늘리기, 상태 바뀐 시각, 활성 좌석 생성 컬럼
-- ============================================================
ALTER TABLE reservation_contents
    MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN status_changed_at DATETIME NULL,
    ADD COLUMN active_seat VARCHAR(100)
        GENERATED ALWAYS AS (CASE WHEN status IN ('PENDING', 'EXPIRING', 'PAID', 'CANCELLING', 'REFUND_FAILED')
                                  THEN movie_Seat END) STORED;

-- 2) 좌석 유니크를 "활성 예약끼리만"으로 바꾼다. 취소(CANCELLED) 행은 active_seat가 NULL이라 같은 좌석을 다시 팔 수 있다.
--    새 인덱스를 먼저 만들고 옛 인덱스를 지운다(그 사이 좌석 중복을 막는 인덱스가 없는 순간이 없도록).
CREATE UNIQUE INDEX uq_reservation_active_seat
    ON reservation_contents (movie_title, movie_place, movie_time, active_seat);
DROP INDEX uq_reservation_seat ON reservation_contents;

-- 3) movie_payment: 결제 상태와 취소 시각. 기존 행은 PAID
ALTER TABLE movie_payment
    ADD COLUMN status       VARCHAR(20) NOT NULL DEFAULT 'PAID',
    ADD COLUMN cancelled_at DATETIME    NULL;

-- 4) 예약에 연결되지 않은 결제(만료 후 결제·금액 불일치)의 자동 환불 선점 기록.
--    paymentId가 PK라 브라우저 요청과 웹훅이 동시에 와도 한쪽만 포트원 취소를 부른다. REFUND_FAILED는 운영자 확인 대상
CREATE TABLE payment_refund (
    paymentId  VARCHAR(100) NOT NULL PRIMARY KEY,
    status     VARCHAR(20)  NOT NULL,             -- REFUNDING / REFUNDED / REFUND_FAILED
    reason     VARCHAR(200) NULL,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 5) 실행 후 확인
-- ============================================================
SHOW INDEX FROM reservation_contents WHERE Key_name IN ('uq_reservation_active_seat', 'uq_reservation_seat');  -- active만 남아야 한다
SELECT COUNT(*) FROM reservation_contents WHERE active_seat IS NULL AND status <> 'CANCELLED';                   -- 0
SELECT status, COUNT(*) FROM movie_payment GROUP BY status;                                                     -- 모두 PAID

-- ============================================================
-- 되돌리기(새 버전 코드를 먼저 이전 버전으로 내린 뒤 실행)
-- ============================================================
-- (a) 먼저 확인: 아래가 모두 0행이어야 옛 제약으로 돌아갈 수 있다.
--     CANCELLED 행이 남아 있으면 같은 좌석의 새 예약과 옛 유니크(movie_Seat)가 충돌하고,
--     REFUND_FAILED(13자)는 VARCHAR(10)에 들어가지 않는다.
-- SELECT status, COUNT(*) FROM reservation_contents
--  WHERE status NOT IN ('PENDING', 'PAID') GROUP BY status;
-- SELECT movie_title, movie_place, movie_time, movie_Seat, COUNT(*) FROM reservation_contents
--  GROUP BY movie_title, movie_place, movie_time, movie_Seat HAVING COUNT(*) > 1 LIMIT 20;
--     0행이 아니면: 취소 행을 백업 테이블로 옮길지 운영자가 정한 뒤 진행한다(이 파일은 행을 지우지 않는다).
--
-- (b) 되돌리기
-- CREATE UNIQUE INDEX uq_reservation_seat ON reservation_contents (movie_title, movie_place, movie_time, movie_Seat);
-- DROP INDEX uq_reservation_active_seat ON reservation_contents;
-- ALTER TABLE reservation_contents DROP COLUMN active_seat, DROP COLUMN status_changed_at,
--     MODIFY COLUMN status VARCHAR(10) NOT NULL DEFAULT 'PENDING';
-- ALTER TABLE movie_payment DROP COLUMN cancelled_at, DROP COLUMN status;   -- 취소 기록이 사라진다. 필요하면 먼저 백업
-- DROP TABLE payment_refund;                                                -- 자동 환불 기록이 사라진다. 필요하면 먼저 백업
