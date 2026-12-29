# syntax=docker/dockerfile:1
#
# Kontekstem builda jest KATALOG GŁÓWNY repozytorium: front bierze typy z libs/ts.

# Pliki statyczne nie zależą od procesora, więc powstają raz, na maszynie budującej.
FROM --platform=$BUILDPLATFORM node:26-alpine AS build
WORKDIR /repo
COPY package.json pnpm-workspace.yaml pnpm-lock.yaml ./
# Node 26 nie ma już corepacka; wersja pnpm i tak stoi tylko w package.json
RUN npm install --global "$(node -p 'require("./package.json").packageManager')"
COPY apps/web/package.json apps/web/
COPY libs/ts/api-client/package.json libs/ts/api-client/
RUN pnpm install --frozen-lockfile --filter web...
COPY libs/ts/api-client libs/ts/api-client
COPY apps/web apps/web
RUN pnpm --filter web build

FROM caddy:2-alpine
COPY apps/web/Caddyfile /etc/caddy/Caddyfile
COPY --from=build /repo/apps/web/dist /srv
