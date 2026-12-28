create table stories (
    id          bigserial primary key,
    seller_id   bigint       not null references users (id) on delete cascade,
    kind        varchar(10)  not null,
    status      varchar(12)  not null default 'READY',
    media_url   varchar(255),
    poster_url  varchar(255),
    caption     varchar(140),
    listing_id  bigint       references listings (id) on delete set null,
    views       integer      not null default 0,
    reports     integer      not null default 0,
    created_at  timestamptz  not null default now(),
    expires_at  timestamptz  not null
);

create index stories_active_idx on stories (status, expires_at);
create index stories_seller_idx on stories (seller_id, created_at desc);
