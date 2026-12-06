create table contact_feedback (
    id          bigserial primary key,
    listing_id  bigint references listings (id) on delete set null,
    seller_id   bigint references users (id) on delete set null,
    request_id  bigint references part_requests (id) on delete set null,
    answer      varchar(20) not null,
    channel     varchar(20),
    source      varchar(40),
    is_test     boolean not null default false,
    created_at  timestamptz not null default now()
);

create index idx_contact_feedback_created on contact_feedback (created_at desc);
create index idx_contact_feedback_seller on contact_feedback (seller_id);
