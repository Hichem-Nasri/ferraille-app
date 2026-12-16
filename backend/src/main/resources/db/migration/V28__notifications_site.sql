create table user_notifications (
    id          bigserial primary key,
    user_id     bigint        not null references users (id) on delete cascade,
    title       varchar(160)  not null,
    body        varchar(1000) not null,
    url         varchar(300),
    read_at     timestamptz,
    created_at  timestamptz   not null default now()
);

create index idx_user_notifications_user on user_notifications (user_id, created_at desc);
