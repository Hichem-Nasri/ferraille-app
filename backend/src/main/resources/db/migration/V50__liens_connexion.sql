create table login_links (
    token_hash varchar(64) primary key,
    user_id    bigint      not null references users (id),
    created_at timestamptz not null default now(),
    expires_at timestamptz not null,
    last_used_at timestamptz
);
create index idx_login_links_user on login_links (user_id);
