create table listing_cleanups (
    id         bigserial primary key,
    listing_id bigint not null references listings (id) on delete cascade,
    kind       varchar(12) not null,
    before     text,
    after      text,
    created_at timestamptz not null default now()
);

create index idx_listing_cleanups_created on listing_cleanups (created_at);
