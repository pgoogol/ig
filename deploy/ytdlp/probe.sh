#!/bin/sh
# Sprawdza, czy yt-dlp pobiera rolki z TEJ maszyny i z TEGO łącza.
#
# Użycie (obraz: docker build --target ytdlp -t reels-ytdlp \
#                  -f services/reels-service/Dockerfile .):
#
#   docker run --rm -v "$PWD/links.txt:/links.txt:ro" reels-ytdlp probe /links.txt
#   docker run --rm -v "$PWD/links.txt:/links.txt:ro" reels-ytdlp \
#     probe /links.txt --proxy socks5h://host:1055
#
# Plik: jeden link w wierszu, puste wiersze i wiersze od # są pomijane.
# PROBE_PAUSE: przerwa między rolkami w sekundach (domyślnie 20), żeby próba
# sama nie wywołała blokady.
#
# Kod wyjścia: 0, gdy wszystkie rolki się pobrały, 1 w przeciwnym razie, 2 przy
# złym wywołaniu. Pobrane pliki znikają po próbie.

set -u

usage() {
    echo "Użycie: probe PLIK_Z_LINKAMI [--proxy ADRES]" >&2
    exit 2
}

[ $# -ge 1 ] || usage
links=$1
shift
proxy=
while [ $# -gt 0 ]; do
    case $1 in
        --proxy) [ $# -ge 2 ] || usage; proxy=$2; shift 2 ;;
        *) usage ;;
    esac
done
[ -r "$links" ] || { echo "Nie mogę odczytać pliku: $links" >&2; exit 2; }

pause=${PROBE_PAUSE:-20}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT INT TERM

total=0
passed=0

# Ten sam zestaw opcji ma później DownloadWorker, żeby próba mówiła o aplikacji.
#
# Format: najpierw gotowy plik z dźwiękiem (`b`), bo Instagram daje w nim H.264,
# które odtworzy każdy telefon. Osobne ścieżki obrazu i dźwięku (`bv*+ba`) mają
# VP9 i trzeba je sklejać, więc są tylko zapasem.
download() {
    set -- --ignore-config --no-playlist --playlist-items 1 --no-progress \
        --socket-timeout 30 --retries 2 --max-filesize 300M \
        --format 'b/bv*+ba' --format-sort res:720 --merge-output-format mp4 \
        --output "$work/video.%(ext)s" --print-to-file "%(channel)s" "$work/author" \
        -- "https://www.instagram.com/reel/$1/"
    if [ -n "$proxy" ]; then
        set -- --proxy "$proxy" "$@"
    fi
    timeout 180 yt-dlp "$@" >"$work/out" 2>"$work/err"
}

report_success() {
    size=$(du -k "$work/video.mp4" | cut -f1)
    seconds=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$work/video.mp4")
    audio=$(ffprobe -v error -select_streams a -show_entries stream=codec_name -of csv=p=0 "$work/video.mp4")
    picture=$(ffprobe -v error -select_streams v -show_entries stream=width,height,codec_name -of csv=p=0 "$work/video.mp4")
    printf 'OK    %-14s %3ss  %6s KB  film %ss  obraz %s  dźwięk %s  autor %s\n' \
        "$1" "$2" "$size" "${seconds%.*}" "$picture" "${audio:-BRAK}" "$(head -n1 "$work/author" 2>/dev/null)"
    [ -n "$audio" ]
}

report_failure() {
    printf 'BŁĄD  %-14s %3ss  kod %s\n' "$1" "$2" "$3"
    if [ "$3" -eq 124 ]; then
        echo "      przekroczony limit 180 s"
    fi
    grep -E 'ERROR|WARNING' "$work/err" | cut -c1-400 | sed 's/^/      /'
}

echo "yt-dlp $(yt-dlp --version), proxy: ${proxy:-brak}"

while IFS= read -r line || [ -n "$line" ]; do
    line=$(printf '%s' "$line" | tr -d '\r')
    case $line in ''|'#'*) continue ;; esac
    code=$(printf '%s' "$line" | sed -nE 's#.*instagram\.com/([^/]+/)?(reels?|p|tv)/([A-Za-z0-9_-]+).*#\3#p')
    total=$((total + 1))
    if [ -z "$code" ]; then
        echo "BŁĄD  to nie jest link do rolki: $line"
        continue
    fi
    [ "$total" -eq 1 ] || sleep "$pause"
    rm -rf "${work:?}"/*
    start=$(date +%s)
    download "$code" </dev/null
    status=$?
    elapsed=$(($(date +%s) - start))
    if [ "$status" -eq 0 ] && [ -s "$work/video.mp4" ]; then
        report_success "$code" "$elapsed" && passed=$((passed + 1))
    else
        report_failure "$code" "$elapsed" "$status"
    fi
done <"$links"

echo "Pobrane z dźwiękiem: $passed z $total"
[ "$total" -gt 0 ] && [ "$passed" -eq "$total" ]
