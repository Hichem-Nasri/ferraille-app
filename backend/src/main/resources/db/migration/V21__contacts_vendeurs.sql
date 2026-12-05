create table seller_contacts (
    id          bigserial primary key,
    request_id  bigint references part_requests (id) on delete set null,
    seller_id   bigint not null references users (id) on delete cascade,
    channel     varchar(20) not null,
    is_test     boolean not null default false,
    created_at  timestamptz not null default now()
);

create index idx_seller_contacts_created on seller_contacts (created_at desc);
create index idx_seller_contacts_request on seller_contacts (request_id, seller_id);
