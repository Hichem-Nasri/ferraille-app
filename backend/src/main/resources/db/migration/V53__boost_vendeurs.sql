alter table users add column if not exists boost_until timestamptz;
alter table listings add column if not exists boosted boolean not null default false;
