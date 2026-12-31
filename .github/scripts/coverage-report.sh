#!/usr/bin/env bash
# Kover 리포트에서 커버리지를 읽어 표를 출력하고, README 배지 그림(SVG)을 만든다 (#335)
#
# 사용법
#   bash .github/scripts/coverage-report.sh summary <리포트 XML> : 전체·계층별 표(마크다운)를 출력한다
#   bash .github/scripts/coverage-report.sh percent <리포트 XML> : 전체 비율만 출력한다 (예: 75.7)
#   bash .github/scripts/coverage-report.sh badge <비율> <출력 SVG> : 배지를 만든다
#
# 줄(LINE) 기준이다. 측정에서 빼는 코드는 app/build.gradle.kts의 kover 설정에 있다
set -euo pipefail

# "이름 검사한줄 전체줄"을 계층마다 한 줄씩, 마지막에 total을 출력한다.
# 패키지와 리포트 전체의 합계는 각 요소의 맨 끝 counter에 있다
read_lines() {
  grep -oE '<package name="[^"]*"|</package>|<counter type="LINE" [^>]*>' "$1" | awk -F'"' '
    /^<package/ { name = $2; next }
    /^<counter/ { missed = $4; covered = $6; next }
    /^<\/package/ {
      if (match(name, /cashnote\/(domain|data|presentation)/)) {
        split(substr(name, RSTART, RLENGTH), part, "/")
        c[part[2]] += covered; t[part[2]] += covered + missed
      }
      covered = 0; missed = 0
    }
    END {
      if (covered + missed == 0) exit 1
      n = split("domain data presentation", order, " ")
      for (i = 1; i <= n; i++) if (t[order[i]] > 0) print order[i], c[order[i]], t[order[i]]
      print "total", covered, covered + missed
    }'
}

print_summary() {
  local lines
  lines="$(read_lines "$1")"
  echo "### 단위 테스트 커버리지"
  echo
  echo "| 계층 | 비율 | 검사한 줄 / 전체 줄 |"
  echo "|---|---|---|"
  awk '{ name = $1 == "total" ? "**전체**" : $1; printf "| %s | %.1f%% | %d / %d |\n", name, 100 * $2 / $3, $2, $3 }' <<< "$lines"
}

print_percent() {
  local lines
  lines="$(read_lines "$1")"
  awk '$1 == "total" { printf "%.1f\n", 100 * $2 / $3 }' <<< "$lines"
}

write_badge() {
  local percent="$1" output="$2"
  if [[ ! "$percent" =~ ^[0-9]{1,3}\.[0-9]$ ]]; then
    echo "비율 형식이 잘못됐습니다: $percent" >&2
    exit 1
  fi
  # 글꼴이 달라도 폭이 맞게 textLength로 고정한다. 초록은 앱의 GreenPrimaryLight
  cat > "$output" <<SVG
<svg xmlns="http://www.w3.org/2000/svg" width="142" height="20" role="img" aria-label="테스트 커버리지 ${percent}%">
  <title>테스트 커버리지 ${percent}%</title>
  <clipPath id="r"><rect width="142" height="20" rx="3"/></clipPath>
  <g clip-path="url(#r)">
    <rect width="94" height="20" fill="#555"/>
    <rect x="94" width="48" height="20" fill="#1B6B5A"/>
  </g>
  <g fill="#fff" font-family="Verdana,'Noto Sans KR','Malgun Gothic',sans-serif" font-size="11" text-anchor="middle">
    <text x="47" y="14" textLength="80">테스트 커버리지</text>
    <text x="118" y="14" textLength="36">${percent}%</text>
  </g>
</svg>
SVG
}

case "${1:-}" in
  summary) print_summary "$2" ;;
  percent) print_percent "$2" ;;
  badge) write_badge "$2" "$3" ;;
  *)
    echo "사용법: coverage-report.sh <summary|percent|badge> ..." >&2
    exit 1
    ;;
esac
