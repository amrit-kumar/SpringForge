#!/usr/bin/env bash
#
# The example application walked through every starter in one run (SF-18). Each step prints what it saw and whether that
# is what the starter promises.
#
#   docker compose up -d        # Kafka, Jaeger, Keycloak
#   mvn clean verify            # builds the example jar
#   ./scripts/demo.sh
#
# Exit code 0 means every check held. A step whose infrastructure is not running is reported as SKIPPED - never as a
# pass - so a quiet run cannot hide a missing piece.

set -uo pipefail
cd "$(dirname "$0")/.."

JAR=springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar
APP=http://localhost:8095
JAEGER=http://localhost:16686
KEYCLOAK=http://localhost:8081
WORK=springforge-example/target/demo
LOG=$WORK/app.log
PASS=0
FAIL=0
SKIP=0
APP_PID=""

ok()   { PASS=$((PASS + 1)); echo "  ok       $1"; }
bad()  { FAIL=$((FAIL + 1)); echo "  FAIL     $1"; }
skip() { SKIP=$((SKIP + 1)); echo "  SKIPPED  $1"; }
now_ms() { python3 -c "import time; print(int(time.time() * 1000))"; }
field() { python3 -c "import sys, json; d = json.load(sys.stdin); print($1)"; }

start_app() {
    java -jar "$JAR" "$@" > "$LOG" 2>&1 &
    APP_PID=$!
    for _ in $(seq 1 60); do curl -s -o /dev/null "$APP/health-ish" && return 0; sleep 1; done
    echo "the example did not start - see $LOG" >&2
    exit 2
}

stop_app() {
    [ -n "$APP_PID" ] || return 0
    kill "$APP_PID" 2>/dev/null
    wait "$APP_PID" 2>/dev/null
    APP_PID=""
    for _ in $(seq 1 20); do curl -s -o /dev/null "$APP/health-ish" || return 0; sleep 1; done
    echo "the example is still answering on $APP after being stopped" >&2
    exit 2
}
trap stop_app EXIT

# call <method> <path> [curl args...]: sets STATUS, TIME (seconds, as curl measured the exchange), BODY and CID (the
# response's correlation id)
call() {
    local method=$1 path=$2
    shift 2
    read -r STATUS TIME <<< "$(curl -s -X "$method" -o "$WORK/body" -D "$WORK/headers" -w '%{http_code} %{time_total}' "$@" "$APP$path")"
    BODY=$(cat "$WORK/body")
    CID=$(grep -i '^x-correlation-id:' "$WORK/headers" | tr -d '\r' | cut -d' ' -f2)
}

wait_for_log() {
    for _ in $(seq 1 "$2"); do grep -q "$1" "$LOG" && return 0; sleep 1; done
    return 1
}

[ -f "$JAR" ] || { echo "no $JAR - run mvn clean verify first" >&2; exit 2; }
mkdir -p "$WORK"

KAFKA_UP=false
(exec 3<>/dev/tcp/localhost/49092) 2>/dev/null && KAFKA_UP=true
JAEGER_UP=false
curl -sf -o /dev/null "$JAEGER/api/services" && JAEGER_UP=true

# The starter's read timeout is 5 s; the demo sets 1 s so the breaker below trips in seconds rather than a minute.
READ_TIMEOUT=--springforge.resilience.http.read-timeout=1s
if $KAFKA_UP; then start_app --spring.profiles.active=kafka "$READ_TIMEOUT"; else start_app "$READ_TIMEOUT"; fi
echo "example running on $APP"

echo
echo "errors and correlation ids (SF-03, SF-04, SF-06)"
call GET /boom
if [ "$STATUS" = 500 ] && echo "$BODY" | grep -q "\"correlationId\":\"$CID\""; then
    ok "an unhandled exception is a 500 problem detail carrying the response's correlation id $CID"
else
    bad "unhandled exception: HTTP $STATUS, header id $CID, body $BODY"
fi
if echo "$BODY" | grep -q "database credentials"; then bad "the 500 leaked the exception message"; else ok "the exception's message stays out of the response"; fi
if wait_for_log "\[$CID\]" 5; then ok "the log carries the same id: $(grep -m1 "\[$CID\]" "$LOG" | cut -c1-90)"; else bad "no log line with $CID"; fi
BOOM_CID=$CID

CALLER="demo-$(now_ms)"
call GET /health-ish -H "X-Correlation-Id: $CALLER"
if [ "$CID" = "$CALLER" ]; then ok "a caller's own id is kept: sent $CALLER, got $CID back"; else bad "sent $CALLER, got '$CID'"; fi

echo
echo "tracing (SF-07)"
if $JAEGER_UP; then
    found=""
    for _ in $(seq 1 20); do
        found=$(curl -s "$JAEGER/api/traces/$BOOM_CID" | field "len(d.get('data') or [])")
        [ "$found" = 1 ] && break
        sleep 1
    done
    if [ "$found" = 1 ]; then ok "Jaeger holds trace $BOOM_CID - the correlation id is the trace id"; else bad "no trace $BOOM_CID in Jaeger"; fi
    tagged=$(curl -s -G "$JAEGER/api/traces" --data-urlencode "service=springforge-example" \
        --data-urlencode "tags={\"correlation.id\":\"$CALLER\"}" | field "len(d.get('data') or [])")
    if [ "$tagged" -ge 1 ] 2>/dev/null; then ok "the caller's id $CALLER finds its trace by tag"; else bad "no trace tagged correlation.id=$CALLER"; fi
else
    skip "tracing: no Jaeger at $JAEGER - docker compose up -d jaeger"
fi

echo
echo "validation (SF-04, SF-05)"
call POST /accounts -H 'Content-Type: application/json' -d '{"name":"","email":"not-an-email","openingBalanceMinor":-5}'
if [ "$STATUS" = 400 ] && echo "$BODY" | grep -q '"name"' && echo "$BODY" | grep -q '"email"' && echo "$BODY" | grep -q '"openingBalanceMinor"'; then
    ok "a bad body is a 400 naming name, email and openingBalanceMinor"
else
    bad "bad body: HTTP $STATUS $BODY"
fi
call POST "/quotes?settleIn=XYZ&days=0" -H 'Content-Type: application/json' -d '{"amountMinor":100,"currency":"ABC"}'
if [ "$STATUS" = 400 ] && echo "$BODY" | grep -q currency && echo "$BODY" | grep -q settleIn && echo "$BODY" | grep -q days; then
    ok "bad query parameters are named like body fields: currency, settleIn, days"
else
    bad "bad quote: HTTP $STATUS $BODY"
fi

echo
echo "idempotency and audit (SF-09, SF-13, SF-14)"
KEY="demo-$(now_ms)"
call POST /accounts -H "Idempotency-Key: $KEY" -H 'Content-Type: application/json' -d '{"name":"Ada","email":"ada@example.local","openingBalanceMinor":1000}'
FIRST=$BODY
call POST /accounts -H "Idempotency-Key: $KEY" -H 'Content-Type: application/json' -d '{"name":"Ada","email":"ada@example.local","openingBalanceMinor":1000}'
if [ "$STATUS" = 200 ] && [ "$BODY" = "$FIRST" ]; then
    ok "the same Idempotency-Key twice returns the first response again: $(echo "$FIRST" | cut -c1-80)"
else
    bad "retry with $KEY: HTTP $STATUS, first $FIRST, second $BODY"
fi
call GET /audit-trail
trail=$(echo "$BODY" | field "'; '.join('%s %s' % (e['action'], 'ok' if e['succeeded'] else 'failed') for e in d)")
if echo "$trail" | grep -q "ACCOUNT_CREATE ok" && echo "$trail" | grep -q "DELIBERATE_FAILURE failed"; then
    ok "the audit trail records success and failure: $(echo "$trail" | cut -c1-90)"
else
    bad "audit trail: $trail"
fi

echo
echo "resilience (SF-12)"
call GET "/call-slow?ms=8000"
if echo "$BODY" | grep -q degraded && awk -v t="$TIME" 'BEGIN { exit !(t < 8) }'; then
    ok "a call to an 8 s dependency, with no timeout set by the caller, came back degraded in $TIME s: $BODY"
else
    bad "slow call: $BODY in $TIME s"
fi
calls=1
while [ "$calls" -lt 20 ] && ! echo "$BODY" | grep -q CallNotPermittedException; do
    call GET "/call-slow?ms=8000"
    calls=$((calls + 1))
done
call GET "/call-slow?ms=8000"
if echo "$BODY" | grep -q CallNotPermittedException; then
    ok "the breaker opened after $((calls - 1)) timed-out calls; the next call came back in $TIME s without trying"
else
    bad "breaker never opened in $calls calls: $BODY"
fi

echo
echo "kafka (SF-10, SF-11)"
if $KAFKA_UP; then
    wait_for_log "partitions assigned" 30
    call POST /events
    EVENT=$(echo "$BODY" | field "d['event']")
    if wait_for_log "handling event $EVENT" 15 && grep "handling event $EVENT" "$LOG" | grep -q "\[$CID\]"; then
        ok "the listener logged the request's correlation id $CID"
    else
        bad "no listener line for $EVENT carrying $CID"
    fi
    call POST "/events?failures=9"
    EVENT=$(echo "$BODY" | field "d['event']")
    if wait_for_log "dead letter $EVENT" 20; then
        ok "a listener that keeps failing: $(grep -c "handling event $EVENT" "$LOG") deliveries, then $(grep -m1 "dead letter $EVENT" "$LOG" | sed 's/.*dead letter/dead letter/' | cut -c1-80)"
    else
        bad "no dead letter for $EVENT"
    fi
else
    skip "kafka: nothing listening on localhost:49092 - docker compose up -d kafka"
fi
stop_app

echo
echo "configuration (SF-17)"
TIMEOUT=""
command -v timeout > /dev/null && TIMEOUT="timeout 90"
$TIMEOUT java -jar "$JAR" --springforge.idempotency.retention=-1h > "$LOG" 2>&1
code=$?
reason=$(grep -m1 "Reason:" "$LOG" | sed 's/^ *//')
if [ "$code" -ne 0 ] && [ -n "$reason" ]; then
    ok "idempotency retention of -1h stops startup (exit $code) - $reason"
else
    bad "bad retention: exit $code, $(tail -3 "$LOG")"
fi

echo
echo "security (SF-08)"
if curl -sf -o /dev/null "$KEYCLOAK/realms/springforge"; then
    token() {
        curl -s -X POST "$KEYCLOAK/realms/springforge/protocol/openid-connect/token" \
            -d "client_id=$1&grant_type=password&username=ada&password=password" | field "d.get('access_token', '')"
    }
    start_app --spring.profiles.active=secure
    mine=$(token springforge-example)
    theirs=$(token billing-service)
    call GET /health-ish -H "Authorization: Bearer $mine"
    if [ "$STATUS" = 200 ]; then ok "a token issued for this service: HTTP 200"; else bad "own token: HTTP $STATUS"; fi
    call GET /health-ish -H "Authorization: Bearer $theirs"
    if [ "$STATUS" = 401 ]; then ok "a token issued for billing-service, same realm and user: HTTP 401"; else bad "billing-service token: HTTP $STATUS"; fi
    call GET /health-ish
    if [ "$STATUS" = 401 ]; then ok "no token: HTTP 401"; else bad "no token: HTTP $STATUS"; fi
    stop_app
else
    skip "security: no springforge realm at $KEYCLOAK - docker compose up -d keycloak"
fi

echo
echo "  $PASS ok, $FAIL failed, $SKIP skipped"
[ "$FAIL" -eq 0 ]
