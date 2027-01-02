create table availability_checks (
    id          bigserial primary key,
    seller_id   bigint      not null references users (id) on delete cascade,
    token       varchar(32) not null unique,
    pieces      integer     not null,
    created_at  timestamptz not null default now(),
    sent_at     timestamptz,
    opened_at   timestamptz,
    wa_error    varchar(200)
);

create index availability_checks_seller on availability_checks (seller_id, created_at);

create table availability_answers (
    check_id     bigint      not null references availability_checks (id) on delete cascade,
    listing_id   bigint      not null references listings (id) on delete cascade,
    answer       varchar(16) not null,
    via_ferraille boolean,
    answered_at  timestamptz not null default now(),
    primary key (check_id, listing_id)
);
