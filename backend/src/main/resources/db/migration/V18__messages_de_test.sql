alter table messages add column is_test boolean not null default false;
alter table contact_events add column is_test boolean not null default false;
update messages set is_test = true;
update contact_events set is_test = true where channel = 'message';
