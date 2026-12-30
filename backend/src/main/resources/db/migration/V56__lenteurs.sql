create table slow_interactions (
    id          bigserial primary key,
    path        varchar(120) not null,
    target      varchar(120) not null,
    event       varchar(30)  not null,
    duration_ms integer      not null,
    device      varchar(10)  not null,
    created_at  timestamptz  not null default now()
);

create index idx_slow_interactions_created on slow_interactions (created_at);
