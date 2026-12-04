create table whatsapp_messages (
    id              bigserial     primary key,
    wa_id           varchar(32)   not null,
    contact_name    varchar(120),
    direction       varchar(3)    not null,
    body            text          not null,
    wa_message_id   varchar(128)  unique,
    created_at      timestamptz   not null default now(),
    read_at         timestamptz
);

create index idx_whatsapp_messages_contact on whatsapp_messages (wa_id, created_at desc);
