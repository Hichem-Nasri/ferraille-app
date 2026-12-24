create table password_resets (
    token_hash varchar(64) primary key,
    user_id    bigint      not null references users (id),
    created_at timestamptz not null default now(),
    expires_at timestamptz not null,
    used_at    timestamptz
);
create index idx_password_resets_user on password_resets (user_id, created_at);
