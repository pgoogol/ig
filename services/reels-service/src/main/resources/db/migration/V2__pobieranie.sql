-- Kiedy rolka ostatnio poszła do Instagrama. Na tym opiera się dobowy limit importu
-- i rozpoznawanie blokady po trzech ostatnich rolkach.
alter table reel add column download_started_at timestamptz;

create index ix_reel_download_started_at on reel (download_started_at);
