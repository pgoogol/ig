-- Zaległe rolki z importu ustępują miejsca tym, na które ktoś czeka. Dotąd mówiła o tym kolumna
-- source, więc rolka wysłana jeszcze raz traciła informację, skąd przyszła.
alter table reel add column if not exists backlog boolean not null default false;

update reel set backlog = true where source = 'META_EXPORT';

-- Przerwaną rolkę worker poznaje po jej stanie, więc czas, w którym ją wziął, jest zbędny.
alter table reel drop column if exists claimed_at;
