create table qr_poster_queue (
    seller_id  bigint primary key references users (id),
    created_at timestamptz not null default now(),
    sent_at    timestamptz,
    status     varchar(20)
);
