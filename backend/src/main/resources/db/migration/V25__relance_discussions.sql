alter table conversations add column escalated_request_id bigint references part_requests (id) on delete set null;
alter table conversations add column escalated_at timestamptz;
