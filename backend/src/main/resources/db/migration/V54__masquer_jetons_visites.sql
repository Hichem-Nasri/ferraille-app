update page_visits
set path = regexp_replace(path, '^/(c|mot-de-passe|publier|suivi|ma-demande|n|r)/.*$', '/\1/…')
where path ~ '^/(c|mot-de-passe|publier|suivi|ma-demande|n|r)/.';
