alter table part_requests add column buyer_token varchar(32);
update part_requests set buyer_token = substr(md5(random()::text || id::text || clock_timestamp()::text), 1, 24) where buyer_token is null;
create unique index idx_part_requests_buyer_token on part_requests (buyer_token);

alter table request_dispatches add column buyer_clicked_at timestamptz;
alter table request_dispatches add column buyer_channel varchar(20);
