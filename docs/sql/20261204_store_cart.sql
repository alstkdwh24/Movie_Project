-- 스토어 장바구니: 상품 가격 컬럼과 장바구니 테이블
-- 새 버전 배포 "전에" 운영 MySQL에서 직접 실행한다. 행을 지우거나 값을 바꾸지 않는다(컬럼·테이블만 더한다).
-- 이전 버전 코드와도 호환된다: 예전 코드는 price를 넣지 않고(NULL), store_cart는 쓰지 않는다.
--
-- 가격(price)이 NULL인 상품은 장바구니에 담을 수 없다(API가 400). 배포 뒤 기존 상품 가격은 아래 3)을 참고해 직접 넣는다.
-- 장바구니에는 가격을 저장하지 않는다. 목록을 볼 때마다 상품 테이블 price로 서버가 다시 계산한다.
--
-- MySQL 8.0의 NULL 허용 컬럼 끝에 추가는 INSTANT로 처리돼 테이블을 다시 만들지 않는다.

-- ============================================================
-- 0) 실행 전 확인(전부 SELECT)
-- ============================================================
SHOW CREATE TABLE delicious;        -- PK가 delicious_number(INT)인지
SHOW CREATE TABLE movie_gifticon;   -- PK가 Gifticon_number(INT)인지
SHOW CREATE TABLE movie_ticket;     -- PK가 movie_ticket_number(INT)인지
SHOW TABLES LIKE 'store_cart';      -- 0행이어야 한다

SELECT COUNT(*) AS delicious_rows FROM delicious;
SELECT COUNT(*) AS gifticon_rows FROM movie_gifticon;
SELECT COUNT(*) AS ticket_rows FROM movie_ticket;

-- ============================================================
-- 1) 상품 가격(원). NULL = 아직 가격 없음(판매하지 않음)
-- ============================================================
ALTER TABLE delicious ADD COLUMN price INT NULL;
ALTER TABLE movie_gifticon ADD COLUMN price INT NULL;
ALTER TABLE movie_ticket ADD COLUMN price INT NULL;

-- ============================================================
-- 2) 장바구니. 회원(username)마다 같은 상품은 한 줄(수량으로 합친다)
--    product_type: SNACK(delicious) / GIFT(movie_gifticon) / TICKET(movie_ticket)
--    상품을 지워도 장바구니 행은 남고 화면에 "판매 종료"로 보인다(외래 키 없음: 상품이 세 테이블에 나뉘어 있다)
-- ============================================================
CREATE TABLE store_cart (
    cart_number    BIGINT      NOT NULL AUTO_INCREMENT,
    username       VARCHAR(100) NOT NULL,
    product_type   VARCHAR(10) NOT NULL,
    product_number INT         NOT NULL,
    quantity       INT         NOT NULL,
    reg_date       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (cart_number),
    UNIQUE KEY uq_store_cart_item (username, product_type, product_number),
    CONSTRAINT ck_store_cart_type CHECK (product_type IN ('SNACK', 'GIFT', 'TICKET')),
    CONSTRAINT ck_store_cart_quantity CHECK (quantity BETWEEN 1 AND 99)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ============================================================
-- 3) (참고, 실행하지 않음) 기존 상품 가격 넣기. 번호·금액을 확인하고 운영자가 직접 실행한다
-- ============================================================
-- SELECT delicious_number, delicious_name, price FROM delicious ORDER BY delicious_number LIMIT 50;
-- UPDATE delicious SET price = 여기에_가격 WHERE delicious_number = 여기에_번호;   -- 1행
-- UPDATE movie_gifticon SET price = 여기에_가격 WHERE Gifticon_number = 여기에_번호; -- 1행
-- UPDATE movie_ticket SET price = 여기에_가격 WHERE movie_ticket_number = 여기에_번호; -- 1행

-- ============================================================
-- 4) 실행 후 확인
-- ============================================================
SHOW CREATE TABLE store_cart;
SELECT COUNT(*) AS priced_snacks FROM delicious WHERE price IS NOT NULL;  -- 배포 직후 0
