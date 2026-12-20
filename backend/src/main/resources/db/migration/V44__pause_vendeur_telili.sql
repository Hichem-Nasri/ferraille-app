update users set requests_paused = true
where full_name like '%تليلي%'
  and (select count(*) from users where full_name like '%تليلي%') = 1;
