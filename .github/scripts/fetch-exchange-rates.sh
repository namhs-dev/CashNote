#!/usr/bin/env bash
# 한국수출입은행 환율을 받아 Pages에 올릴 exchange-rates.json을 만든다 (#141)
#
# 사용법: bash .github/scripts/fetch-exchange-rates.sh <api|reuse>
#   api   : API에서 새로 받는다. 예약·수동 실행에서 쓴다
#   reuse : 지금 공개된 JSON을 받아 그대로 쓴다. 문서만 바뀌어 배포할 때 환율이 바뀌지 않게 하고,
#           API가 한도 초과여도 문서는 배포할 수 있게 한다. 아직 공개된 JSON이 없으면(404) api로 넘어간다
#
# 환경 변수
#   EXCHANGE_RATE_API_KEY : 인증키 (api 모드에서 필요)
#   OUTPUT                : 출력 파일 (기본 docs/exchange-rates.json)
#
# 인증키가 로그에 남지 않게 요청 URL과 응답 본문은 출력하지 않는다. set -x를 쓰지 않는다
set -euo pipefail

readonly API_URL="https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON"
readonly PUBLISHED_URL="https://namhs-dev.github.io/CashNote/exchange-rates.json"
readonly SOURCE_NAME="한국수출입은행"
# 앱의 ExchangeRateRemoteDataSource.MAX_LOOKBACK_DAYS와 같다.
# 추석·설 연휴(주말 포함 최대 7~9일)에도 직전 영업일에 닿을 만큼 넉넉히 둔다
readonly MAX_LOOKBACK_DAYS=10
readonly OUTPUT="${OUTPUT:-docs/exchange-rates.json}"

mode="${1:-}"
work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT

fail() {
  echo "::error::$1"
  exit 1
}

# 출력 JSON 형식 검사: 날짜, 환율 1개 이상, 모든 항목에 통화 코드와 매매 기준율
is_valid_output() {
  jq -e '
    (.date | type == "string" and test("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))
    and (.rates | type == "array" and length > 0)
    and all(.rates[];
      (.cur_unit | type == "string" and length > 0)
      and (.deal_bas_r | type == "string" and length > 0))
  ' "$1" > /dev/null 2>&1
}

fetch_from_api() {
  [ -n "${EXCHANGE_RATE_API_KEY:-}" ] || fail "EXCHANGE_RATE_API_KEY Secret이 없습니다"

  local response="$work_dir/response.json"
  local days_back search_date error_code
  # 주말·공휴일이거나 오전 11시 이전이면 빈 배열이 오므로, 한국 시간 오늘부터 하루씩 거슬러 올라간다
  for ((days_back = 0; days_back < MAX_LOOKBACK_DAYS; days_back++)); do
    search_date="$(TZ=Asia/Seoul date -d "$days_back days ago" +%Y%m%d)"

    if ! curl -sS -L --fail --max-time 20 --retry 2 --retry-delay 5 \
      -G "$API_URL" \
      --data-urlencode "authkey=$EXCHANGE_RATE_API_KEY" \
      --data-urlencode "searchdate=$search_date" \
      --data-urlencode "data=AP01" \
      -o "$response"; then
      fail "환율 API 요청 실패 ($search_date)"
    fi

    jq -e 'type == "array"' "$response" > /dev/null 2>&1 ||
      fail "환율 API 응답이 JSON 배열이 아닙니다 ($search_date)"

    # 1: 성공, 2: DATA 코드 오류, 3: 인증코드 오류, 4: 일일 제한 횟수 마감
    error_code="$(jq -r 'map(select(.result != 1)) | first | .result // empty' "$response")"
    [ -z "$error_code" ] || fail "환율 API 오류 (result=$error_code, $search_date)"

    if [ "$(jq 'length' "$response")" -gt 0 ]; then
      jq --indent 2 \
        --arg date "${search_date:0:4}-${search_date:4:2}-${search_date:6:2}" \
        --arg generatedAt "$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
        --arg source "$SOURCE_NAME" \
        '{date: $date, generatedAt: $generatedAt, source: $source, rates: map(del(.result))}' \
        "$response" > "$work_dir/output.json"
      echo "API에서 환율을 받았습니다 (기준일 $search_date)"
      return 0
    fi
    echo "$search_date: 데이터 없음, 하루 전으로"
  done
  fail "최근 ${MAX_LOOKBACK_DAYS}일 동안 환율 데이터가 없습니다"
}

# 공개된 JSON을 받는다. 없으면(404) 1을 돌려준다
fetch_published() {
  local status
  status="$(curl -sS -L --max-time 20 --retry 2 --retry-delay 5 \
    -o "$work_dir/output.json" -w '%{http_code}' "$PUBLISHED_URL")" ||
    fail "공개된 환율 JSON 요청 실패"

  case "$status" in
    200)
      echo "공개된 환율 JSON을 다시 씁니다"
      return 0
      ;;
    404)
      echo "공개된 환율 JSON이 아직 없어 API에서 받습니다"
      return 1
      ;;
    *) fail "공개된 환율 JSON 요청 실패 (HTTP $status)" ;;
  esac
}

case "$mode" in
  api) fetch_from_api ;;
  reuse) fetch_published || fetch_from_api ;;
  *) fail "사용법: $0 <api|reuse>" ;;
esac

is_valid_output "$work_dir/output.json" || fail "환율 JSON 형식이 올바르지 않습니다"

mkdir -p "$(dirname "$OUTPUT")"
cp "$work_dir/output.json" "$OUTPUT"
echo "$OUTPUT: 기준일 $(jq -r '.date' "$OUTPUT"), 통화 $(jq '.rates | length' "$OUTPUT")개, 생성 $(jq -r '.generatedAt' "$OUTPUT")"
