create table request_matches (
    id              bigserial primary key,
    request_id      bigint        not null references part_requests (id) on delete cascade,
    listing_id      bigint        not null references listings (id) on delete cascade,
    strong          boolean       not null default false,
    notified_at     timestamptz,
    created_at      timestamptz   not null default now(),
    unique (request_id, listing_id)
);

create index idx_request_matches_pending on request_matches (notified_at, created_at desc);
