create table seller_notifications (
    code        varchar(24)   primary key,
    seller_id   bigint        not null references users (id),
    url         varchar(300)  not null,
    created_at  timestamptz   not null default now(),
    wa_sent_at  timestamptz,
    wa_error    varchar(200)
);

create index idx_seller_notifications_seller on seller_notifications (seller_id, created_at desc);
