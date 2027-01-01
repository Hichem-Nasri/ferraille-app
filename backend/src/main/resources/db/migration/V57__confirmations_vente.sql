create table sale_confirmations (
    id          bigserial primary key,
    listing_id  bigint not null references listings (id) on delete cascade,
    seller_id   bigint not null references users (id) on delete cascade,
    feedback_id bigint references contact_feedback (id) on delete set null,
    token       varchar(40) not null unique,
    created_at  timestamptz not null default now(),
    sent_at     timestamptz,
    answer      varchar(10),
    answered_at timestamptz
);

create unique index uq_sale_confirmations_listing on sale_confirmations (listing_id);

insert into sale_confirmations (listing_id, seller_id, feedback_id, token)
select distinct on (f.listing_id) f.listing_id, l.seller_id, f.id, substr(md5(random()::text || f.id::text), 1, 24)
from contact_feedback f join listings l on l.id = f.listing_id
where f.answer = 'BOUGHT' and not f.is_test and f.created_at > now() - interval '3 days' and l.status = 'ACTIVE'
order by f.listing_id, f.created_at desc;
