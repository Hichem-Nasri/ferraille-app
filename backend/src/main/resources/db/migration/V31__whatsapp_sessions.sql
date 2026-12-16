create table whatsapp_sessions (
    wa_id       varchar(20) primary key,
    kind        varchar(20) not null,
    data        text        not null default '{}',
    updated_at  timestamptz not null default now()
);
