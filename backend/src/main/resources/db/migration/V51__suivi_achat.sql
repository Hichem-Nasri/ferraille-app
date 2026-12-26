alter table part_requests add column if not exists buyer_followup_at timestamptz;
alter table part_requests add column if not exists outcome varchar(20);
alter table part_requests add column if not exists outcome_at timestamptz;
