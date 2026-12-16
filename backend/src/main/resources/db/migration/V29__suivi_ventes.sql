alter table request_dispatches add column followup_token varchar(40);
alter table request_dispatches add column followup_at timestamptz;
create unique index idx_request_dispatches_followup on request_dispatches (followup_token);
