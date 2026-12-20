update listings set price = 350 where id = 104 and trim(title) = '2 feu avant golf 4 prix 350 dt' and (price is null or price < 5);
update listings set category = 'ECLAIRAGE' where id = 104 and trim(title) = '2 feu avant golf 4 prix 350 dt' and category = 'AUTRE';
update listings set title = 'Feux avant Golf 4 (la paire)' where id = 104 and trim(title) = '2 feu avant golf 4 prix 350 dt';
