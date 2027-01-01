-- Zaległe rolki z importu ustępują miejsca tym, na które ktoś czeka. Dotąd mówiła o tym kolumna
-- source, więc rolka wysłana jeszcze raz traciła informację, skąd przyszła.
alter table reel add column if not exists backlog boolean not null default false;

update reel set backlog = true where source = 'META_EXPORT';

-- Przerwaną rolkę worker poznaje po jej stanie, więc czas, w którym ją wziął, jest zbędny.
alter table reel drop column if exists claimed_at;

-- Notatka nie ma już pola confidence. Znika też z zapisanych, bo Hibernate nie odczyta notatki
-- z polem, którego nie zna.
update reel set result = result - 'confidence' where result is not null;
