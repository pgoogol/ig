-- chat_id to czat, który czeka na wynik: po wysłaniu znika. Kolumny notified_at nikt nie
-- zapisywał.
alter table reel drop column if exists notified_at;

-- Ta sama przerwa odnawia się co pół godziny, a alarm ma przyjść raz.
alter table worker_pause add column if not exists notified boolean not null default false;
