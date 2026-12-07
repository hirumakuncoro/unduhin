#!/usr/bin/env bash
# Pemakaian: ./scripts/release.sh 0.1.0
# Memvalidasi versi, memastikan working tree bersih dan tag belum ada, lalu membuat + push tag vX.Y.Z (memicu CI).
set -euo pipefail
v="${1:-}"
[[ "$v" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]] || { echo "Pemakaian: $0 MAJOR.MINOR.PATCH (contoh: 0.1.0)"; exit 1; }
(( BASH_REMATCH[2] < 100 && BASH_REMATCH[3] < 100 )) || { echo "MINOR dan PATCH harus < 100"; exit 1; }
[[ -z "$(git status --porcelain)" ]] || { echo "Ada perubahan yang belum di-commit."; exit 1; }
git rev-parse "v$v" >/dev/null 2>&1 && { echo "Tag v$v sudah ada."; exit 1; }
git fetch --tags -q
last=$(git tag --list 'v[0-9]*' --sort=-v:refname | head -1 || true)
echo "Rilis terakhir: ${last:-<belum ada>}  ->  baru: v$v"
read -rp "Push tag v$v ke origin? [y/N] " ok
[[ "$ok" == y ]] || exit 1
git tag -a "v$v" -m "Unduhin v$v"
git push origin "v$v"
