alter table users add column makes varchar(400);
alter table users add column publish_token varchar(40);
create unique index uq_users_publish_token on users (publish_token);

create table request_dispatches (
    id           bigserial primary key,
    request_id   bigint        not null references part_requests (id) on delete cascade,
    seller_id    bigint        not null references users (id) on delete cascade,
    token        varchar(40)   not null unique,
    sent_at      timestamptz,
    answered_at  timestamptz,
    answer       varchar(10),
    price        numeric(12, 3),
    note         varchar(300),
    created_at   timestamptz   not null default now(),
    unique (request_id, seller_id)
);

create index idx_dispatch_seller on request_dispatches (seller_id);
create index idx_dispatch_request on request_dispatches (request_id);
