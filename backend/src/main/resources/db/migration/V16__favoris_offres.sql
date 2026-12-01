create table listing_favorites (
    listing_id      bigint        not null references listings (id) on delete cascade,
    client_key      varchar(64)   not null,
    created_at      timestamptz   not null default now(),
    primary key (listing_id, client_key)
);

create index idx_listing_favorites_key on listing_favorites (client_key, created_at desc);

alter table listings add column favorites_count integer not null default 0;

alter table messages add column offer_price numeric(10, 2);
