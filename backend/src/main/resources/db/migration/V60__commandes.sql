create table piece_orders (
    id              bigserial primary key,
    listing_id      bigint       not null references listings (id) on delete cascade,
    seller_id       bigint       not null references users (id) on delete cascade,
    buyer_name      varchar(80)  not null,
    buyer_phone     varchar(20)  not null,
    city            varchar(60)  not null,
    mode            varchar(16)  not null,
    final_mode      varchar(16),
    note            varchar(300),
    status          varchar(16)  not null default 'NEW',
    buyer_token     varchar(32)  not null unique,
    seller_token    varchar(32)  not null unique,
    source          varchar(40),
    is_test         boolean      not null default false,
    created_at      timestamptz  not null default now(),
    seller_sent_at  timestamptz,
    seller_error    varchar(200),
    seller_opened_at timestamptz,
    answered_at     timestamptz,
    buyer_sent_at   timestamptz,
    buyer_error     varchar(200),
    done_at         timestamptz,
    followup_sent_at timestamptz,
    admin_alerted_at timestamptz
);

create index piece_orders_listing on piece_orders (listing_id, created_at desc);
create index piece_orders_phone on piece_orders (buyer_phone, created_at desc);
