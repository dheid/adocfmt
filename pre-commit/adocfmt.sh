#!/bin/sh
set -e

ADOCFMT_VERSION="${ADOCFMT_VERSION:-0.4.0}" # x-release-please-version
ADOCFMT_RELEASE_URL="https://github.com/dheid/adocfmt/releases/download/v${ADOCFMT_VERSION}"

die() {
  echo "adocfmt: $1" >&2
  exit 2
}

# fetch URL FILE
fetch() {
  if command -v curl > /dev/null 2>&1; then
    curl -fsSL -o "$2" "$1" || die "download failed: $1"
  else
    wget -q -O "$2" "$1" || die "download failed: $1"
  fi
}

sha256() {
  if command -v sha256sum > /dev/null 2>&1; then
    sha256sum < "$1"
  else
    shasum -a 256 < "$1"
  fi
}

# Downloads the release jar to $1 and moves it there only if its checksum matches.
download() {
  if ! command -v curl > /dev/null 2>&1 && ! command -v wget > /dev/null 2>&1; then
    die "neither curl nor wget found; install one to download adocfmt"
  fi
  if ! command -v sha256sum > /dev/null 2>&1 && ! command -v shasum > /dev/null 2>&1; then
    die "neither sha256sum nor shasum found; cannot verify the download"
  fi

  cache_dir="${1%/*}"
  (umask 077 && mkdir -p "$cache_dir") || die "cannot create cache directory: $cache_dir"

  tmp_jar=
  tmp_sums=
  trap 'rm -f "$tmp_jar" "$tmp_sums"' EXIT
  trap 'exit 2' HUP INT TERM
  tmp_jar=$(mktemp "$cache_dir/download.XXXXXX") || die "cannot write to cache directory: $cache_dir"
  tmp_sums=$(mktemp "$cache_dir/download.XXXXXX") || die "cannot write to cache directory: $cache_dir"

  echo "adocfmt: downloading adocfmt ${ADOCFMT_VERSION} from ${ADOCFMT_RELEASE_URL}/adocfmt.jar" >&2
  fetch "${ADOCFMT_RELEASE_URL}/adocfmt.jar" "$tmp_jar"
  fetch "${ADOCFMT_RELEASE_URL}/checksums.txt" "$tmp_sums"

  # Releases up to 0.3.2 list the file with its build directory (<hash>  cli/target/adocfmt.jar),
  # later ones without it.
  expected=$(awk '{ name = $2; sub(/^\*/, "", name); sub(/.*\//, "", name) }
    name == "adocfmt.jar" { print $1; exit }' "$tmp_sums") || die "cannot read checksums.txt"
  [ -n "$expected" ] || die "no checksum for adocfmt.jar in checksums.txt"
  actual=$(sha256 "$tmp_jar") || die "cannot compute the checksum of adocfmt.jar"
  [ "${actual%% *}" = "$expected" ] || die "checksum mismatch for adocfmt.jar ${ADOCFMT_VERSION}"

  mv -f "$tmp_jar" "$1" || die "cannot write to cache directory: $cache_dir"
  # exec does not run the EXIT trap.
  rm -f "$tmp_sums"
  trap - EXIT HUP INT TERM
}

if [ -z "$ADOCFMT_JAR" ]; then
  # The XDG Base Directory Specification ignores relative paths.
  case "$XDG_CACHE_HOME" in
    /*) cache_home="$XDG_CACHE_HOME" ;;
    *) cache_home="$HOME/.cache" ;;
  esac
  ADOCFMT_JAR="$cache_home/adocfmt/adocfmt-${ADOCFMT_VERSION}.jar"
  [ -f "$ADOCFMT_JAR" ] || download "$ADOCFMT_JAR"
fi

command -v java > /dev/null 2>&1 || die "java not found on PATH; install Java 17 or later"

exec java -jar "$ADOCFMT_JAR" "$@"
