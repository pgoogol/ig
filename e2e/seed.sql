-- Zmyślone rolki na różne tematy, do pustej bazy testów E2E.
insert into reel (id, shortcode, url, source, collection, status, attempts, next_attempt_at,
                  last_error, author, caption, duration_s, video_path, downloaded_at, result,
                  content_type, analysis_model, prompt_version, created_at, updated_at)
select gen_random_uuid(), code, 'https://www.instagram.com/reel/' || code || '/', source,
       collection, status, attempts, now() + retry_in, last_error, author, caption, 42,
       case when result is not null then code || '.mp4' end,
       case when result is not null then now() - age end,
       result::jsonb, result::jsonb ->> 'type', 'gemini-test', 'v1', now() - age, now() - age
from (values
  ('ZUREK000001', 'TELEGRAM', null, 'ANALYZED', 0, null::interval, null, 'kuchnia_babci',
   'Żurek jak u babci 🥣 Zapisz na niedzielę! #żurek #obiad', interval '1 hour', '{
     "type": "Przepis", "title": "Żurek na zakwasie w 40 minut",
     "summary": "Domowy żurek z białą kiełbasą i jajkiem, 4 porcje.",
     "sections": [
       {"heading": "Składniki", "numbered": false, "items": [
         "zakwas żytni: 500 ml", "biała kiełbasa: 4 sztuki", "wędzony boczek: 150 g",
         "czosnek: 3 ząbki", "majeranek: 1 łyżka", "śmietana 18%: 100 ml",
         "jajka na twardo: 4 sztuki"]},
       {"heading": "Przygotowanie", "numbered": true, "items": [
         "Podsmaż boczek pokrojony w kostkę, aż wytopi się tłuszcz.",
         "Dolej 1,5 l wody, włóż kiełbasę i gotuj 20 minut na małym ogniu.",
         "Wlej zakwas, ciągle mieszając, i zagotuj.",
         "Dodaj roztarty czosnek i majeranek, zahartuj śmietanę i wlej do garnka.",
         "Podawaj z połówkami jajek."]}],
     "missingInfo": ["ile soli dodać na końcu"],
     "tags": ["żurek", "obiad", "kuchnia polska"], "confidence": 0.95}'),
  ('ZAKOPANE001', 'META_EXPORT', 'Na weekend', 'ANALYZED', 0, null, null, 'gorskie.sciezki',
   'Zakopane bez nart? Da się!', interval '1 day', '{
     "type": "Podróże", "title": "Zakopane zimą bez nart",
     "summary": "Trzy spacery i termy na jeden dzień, bez samochodu.",
     "sections": [
       {"heading": "Miejsca", "numbered": false, "items": [
         "Dolina Kościeliska: 2 godziny w jedną stronę, po płaskim",
         "Kalatówki: herbata z widokiem, 40 minut od Kuźnic", "Termy Chochołowskie: po 18:00 luźniej"]},
       {"heading": "Plan dnia", "numbered": true, "items": [
         "8:30 bus z dworca do Kir.", "13:00 obiad w schronisku Ornak.", "18:00 termy."]}],
     "missingInfo": ["ceny biletów na termy", "rozkład busów w święta"],
     "tags": ["Tatry", "zima", "spacer"], "confidence": 0.9}'),
  ('PLECY000001', 'TELEGRAM', null, 'ANALYZED', 0, null, null, 'ruch.na.co.dzien',
   'Plecy bez bólu', interval '3 days', '{
     "type": "Trening", "title": "Mocne plecy w kwadrans bez sprzętu",
     "summary": "Cztery ćwiczenia na dywanie, trzy serie po 40 sekund.",
     "sections": [{"heading": "Ćwiczenia", "numbered": true, "items": [
       "Pies z głową w dół: 40 sekund", "Superman: 40 sekund, unoś ręce i nogi naraz",
       "Deska bokiem: po 20 sekund na stronę", "Koci grzbiet: 40 sekund, powoli"]}],
     "missingInfo": [], "tags": ["plecy", "bez sprzętu"], "confidence": 0.9}'),
  ('LAWENDA0001', 'API', null, 'ANALYZED', 0, null, null, null, null, interval '9 days', '{
     "type": "Ogród", "title": "Lawenda z własnych sadzonek",
     "summary": "Jak rozmnożyć lawendę w miesiąc na parapecie.",
     "sections": [{"heading": "Kroki", "numbered": true, "items": [
       "Utnij 10 cm pędu bez kwiatów.", "Oberwij dolne liście i zanurz koniec w ukorzeniaczu.",
       "Wsadź w wilgotne podłoże i przykryj słoikiem."]}],
     "missingInfo": [], "tags": ["lawenda", "sadzonki"], "confidence": 0.8}'),
  ('ZDJECIE0001', 'TELEGRAM', null, 'FAILED', 1, null, 'W tym poście nie ma filmu', null, null,
   interval '2 hours', null),
  ('ZDJECIE0002', 'TELEGRAM', null, 'FAILED', 1, null, 'W tym poście nie ma filmu', null, null,
   interval '3 hours', null),
  ('CZEKA000001', 'TELEGRAM', null, 'NEW', 1, interval '45 minutes',
   'Instagram nie odesłał rolki: została usunięta albo blokuje pobieranie', null, null,
   interval '10 minutes', null)
) as seed (code, source, collection, status, attempts, retry_in, last_error, author, caption, age,
           result);

insert into worker_pause (worker, paused_until, reason)
values ('ANALYSIS', now() + interval '20 minutes', 'Wyczerpany dzienny limit Gemini');
