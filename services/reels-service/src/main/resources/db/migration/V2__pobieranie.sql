-- Kiedy rolka ostatnio poszła do Instagrama. Na tym opiera się dobowy limit importu.
alter table reel add column download_started_at timestamptz;

create index ix_reel_download_started_at on reel (download_started_at);

-- Ile blokad było od ostatniej odpowiedzi Instagrama. Każda kolejna wydłuża przerwę.
alter table worker_pause add column blocks_in_row integer not null default 0;
