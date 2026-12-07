create table conversations (
    id                  bigserial primary key,
    listing_id          bigint        not null references listings (id) on delete cascade,
    seller_id           bigint        not null references users (id),
    buyer_id            bigint        references users (id),
    buyer_name          varchar(80)   not null,
    buyer_phone         varchar(30)   not null,
    buyer_token         varchar(64)   not null unique,
    seller_token        varchar(64)   not null unique,
    source              varchar(40),
    is_test             boolean       not null default false,
    status              varchar(12)   not null default 'OPEN',
    sold_by             varchar(10),
    sold_at             timestamptz,
    buyer_read_at       timestamptz,
    seller_read_at      timestamptz,
    last_message_at     timestamptz   not null default now(),
    last_author         varchar(10),
    seller_link_sent_at timestamptz,
    created_at          timestamptz   not null default now()
);

create index idx_conversations_seller on conversations (seller_id, last_message_at desc);
create index idx_conversations_last on conversations (last_message_at desc);
create index idx_conversations_listing_phone on conversations (listing_id, buyer_phone);

create table chat_messages (
    id                  bigserial primary key,
    conversation_id     bigint        not null references conversations (id) on delete cascade,
    author              varchar(10)   not null,
    body                varchar(1000) not null,
    created_at          timestamptz   not null default now()
);

create index idx_chat_messages_conversation on chat_messages (conversation_id, id);
