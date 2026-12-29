-- Szukanie nie rozróżnia wielkości liter ani polskich znaków, więc „zurek" znajdzie „Żurek".
-- Wspólna funkcja pilnuje, żeby zapytanie i treść rolki przeszły tę samą zamianę.
create or replace function plain_text(value text) returns text
    language sql immutable parallel safe
    return translate(lower(value), 'ąćęłńóśźż', 'acelnoszz');

-- Każde słowo zapytania musi gdzieś wystąpić, w dowolnej kolejności i także jako część
-- dłuższego: „cytryn" znajdzie cytrynę i cytryny.
create or replace function contains_words(content text, query text) returns boolean
    language sql immutable parallel safe
    return not exists (
        select from regexp_split_to_table(trim(plain_text(query)), '\s+') as word
        where strpos(content, word) = 0);

-- Kolumnę liczy baza, więc żaden zapis nie może jej pominąć.
alter table reel add column if not exists search_text text not null generated always as (
    plain_text(
        coalesce(author, '') || ' ' || coalesce(caption, '') || ' ' ||
        coalesce(content_type, '') || ' ' ||
        coalesce(result ->> 'title', '') || ' ' || coalesce(result ->> 'summary', '') || ' ' ||
        coalesce(result ->> 'tags', '') || ' ' ||
        coalesce(jsonb_path_query_array(result, '$.sections[*].heading')::text, '') || ' ' ||
        coalesce(jsonb_path_query_array(result, '$.sections[*].items[*]')::text, ''))
) stored;
