-- Rolka może być o czymkolwiek, więc typ nazywa model, a wcześniejsze typy podpowiadają mu
-- same rolki. Słownik trzeba by uzupełniać migracją przy każdym nowym temacie.
alter table reel drop constraint if exists fk_reel_content_type;

drop table if exists content_type;
