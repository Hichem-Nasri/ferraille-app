create table app_settings (
    key varchar(60) primary key,
    value text not null
);

create table push_subscriptions (
    id bigserial primary key,
    user_id bigint not null references users(id) on delete cascade,
    endpoint text not null unique,
    last_title varchar(120),
    last_body varchar(300),
    last_url varchar(300),
    last_sent_at timestamptz,
    created_at timestamptz not null default now()
);

create index push_subscriptions_user_idx on push_subscriptions(user_id);
