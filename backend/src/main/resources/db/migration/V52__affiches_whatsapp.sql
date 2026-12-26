create table if not exists qr_poster_wa (
    seller_id bigint primary key references users(id),
    queued_at timestamptz not null default now(),
    sent_at timestamptz,
    status varchar(80)
);
