update request_dispatches d set sent_at = now()
from users u
where u.id = d.seller_id and d.sent_at is null
  and (u.email is not null or u.password_hash is not null or u.facebook_id is not null
       or exists (select 1 from push_subscriptions p where p.user_id = u.id));
