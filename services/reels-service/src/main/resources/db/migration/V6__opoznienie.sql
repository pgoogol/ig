-- Po kilku nieudanych próbach następna jest dopiero za dobę. Czat dowiaduje się o tym raz, zamiast
-- czekać w ciszy.
alter table reel add column if not exists delay_notified boolean not null default false;
