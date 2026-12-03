alter table request_dispatches add column wa_sent_at timestamptz;
alter table request_dispatches add column wa_error varchar(200);
