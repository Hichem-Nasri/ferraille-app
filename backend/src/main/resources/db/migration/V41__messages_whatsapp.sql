alter table seller_notifications alter column seller_id drop not null;
alter table seller_notifications add column if not exists phone varchar(32);
update seller_notifications n set phone = coalesce(nullif(u.whatsapp, ''), u.phone) from users u where u.id = n.seller_id and n.phone is null;
create index if not exists idx_seller_notifications_phone on seller_notifications (phone, created_at desc);
