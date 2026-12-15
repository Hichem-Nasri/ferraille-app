alter table users add column notify_email varchar(160);
alter table users add column email_opt_out boolean not null default false;

create table email_log (
    id bigserial primary key,
    user_id bigint not null references users(id) on delete cascade,
    url varchar(300),
    sent_at timestamptz not null default now()
);
create index idx_email_log_user_sent on email_log (user_id, sent_at desc);
