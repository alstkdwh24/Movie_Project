-- 장바구니 테스트용(H2 MySQL 모드). 상품 테이블은 장바구니가 읽는 컬럼만 두고, store_cart는 docs/sql/20261204_store_cart.sql과 같게 맞춘다
create table delicious (
    delicious_number int auto_increment primary key,
    delicious_name varchar(100),
    price int null
);
create table movie_gifticon (
    Gifticon_number int auto_increment primary key,
    Gifticon_name varchar(100),
    price int null
);
create table movie_ticket (
    movie_ticket_number int auto_increment primary key,
    movie_ticket_name varchar(100),
    price int null
);
create table store_cart (
    cart_number bigint not null auto_increment,
    username varchar(100) not null,
    product_type varchar(10) not null,
    product_number int not null,
    quantity int not null,
    reg_date datetime not null default current_timestamp,
    primary key (cart_number),
    constraint uq_store_cart_item unique (username, product_type, product_number),
    constraint ck_store_cart_type check (product_type in ('SNACK', 'GIFT', 'TICKET')),
    constraint ck_store_cart_quantity check (quantity between 1 and 99)
);
