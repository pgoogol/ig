-- Słownik typów materiałów. Nowy typ to nowy wiersz, a nie zmiana w kodzie.
create table content_type (
    code text primary key,
    name text not null
);

insert into content_type (code, name) values
    ('RECIPE', 'Przepis'),
    ('TIP', 'Porada'),
    ('WORKOUT', 'Trening'),
    ('OTHER', 'Inne');

-- Tabela reel jest jednocześnie kolejką i magazynem wyników. Worker bierze
-- wiersz w stanie oczekiwania (NEW, DOWNLOADED), więc restart nie gubi rolek.
create table reel (
    id              uuid        primary key,
    shortcode       text        not null,
    url             text        not null,
    source          text        not null,
    collection      text,

    status          text        not null,
    attempts        integer     not null default 0,
    next_attempt_at timestamptz,
    claimed_at      timestamptz,
    last_error      text,

    caption         text,
    author          text,
    duration_s      integer,
    video_path      text,
    downloaded_at   timestamptz,

    content_type    text,
    result          jsonb,
    analysis_model  text,
    prompt_version  text,

    chat_id         bigint,
    notified_at     timestamptz,

    version         integer     not null default 0,
    created_at      timestamptz not null,
    updated_at      timestamptz not null,

    constraint uq_reel_shortcode unique (shortcode),
    constraint fk_reel_content_type foreign key (content_type) references content_type (code),
    constraint ck_reel_source check (source in ('TELEGRAM', 'META_EXPORT', 'CHROME_EXT', 'API')),
    constraint ck_reel_status check (status in
        ('NEW', 'DOWNLOADING', 'DOWNLOADED', 'ANALYZING', 'ANALYZED', 'FAILED'))
);

create index ix_reel_status_next_attempt on reel (status, next_attempt_at);
create index ix_reel_content_type on reel (content_type);
create index ix_reel_created_at on reel (created_at desc);

-- Przerwa całego workera, np. po blokadzie Instagrama. Leży w bazie, żeby
-- restart aplikacji jej nie skasował.
create table worker_pause (
    worker       text        primary key,
    paused_until timestamptz not null,
    reason       text        not null,

    constraint ck_worker_pause_worker check (worker in ('DOWNLOAD', 'ANALYSIS'))
);
