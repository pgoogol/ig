# syntax=docker/dockerfile:1
#
# Kontekstem builda jest KATALOG GŁÓWNY repozytorium: moduł należy do reaktora
# i nie zbuduje się bez root POM-u ani bez reels-domain.
#
# Etap `ytdlp` da się zbudować osobno (--target ytdlp). Nie wymaga Mavena, więc
# mieści się na najmniejszej maszynie, na której chcesz sprawdzić pobieranie.

# Jar jest niezależny od architektury, więc powstaje raz, na maszynie budującej.
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml lombok.config ./
COPY services/reels-domain services/reels-domain
COPY services/reels-service services/reels-service
# Testy i Spotless jadą w CI, nie w obrazie.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q --no-transfer-progress -pl services/reels-service -am \
      -DskipTests -Dspotless.check.skip=true package

FROM eclipse-temurin:25-jre-alpine AS ytdlp
# ffmpeg skleja osobne ścieżki obrazu i dźwięku, ffprobe odczytuje długość
RUN apk add --no-cache ffmpeg python3
COPY deploy/ytdlp/requirements.txt /tmp/requirements.txt
# --require-hashes: instaluje się dokładnie to, co jest w repo, albo nic
RUN python3 -m venv /opt/ytdlp \
    && /opt/ytdlp/bin/pip install --no-cache-dir --disable-pip-version-check \
         --require-hashes --only-binary :all: -r /tmp/requirements.txt \
    && ln -s /opt/ytdlp/bin/yt-dlp /usr/local/bin/yt-dlp \
    && rm /tmp/requirements.txt
COPY --chmod=755 deploy/ytdlp/probe.sh /usr/local/bin/probe
# aplikacja nie potrzebuje roota; stały uid ułatwia prawa do wolumenu
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app \
    && mkdir -p /data/reels && chown -R app:app /data
USER app
WORKDIR /home/app

FROM ytdlp AS runtime
WORKDIR /app
COPY --from=build /build/services/reels-service/target/reels-service-*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
