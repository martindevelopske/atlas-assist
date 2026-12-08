#!/bin/sh
# Places a scripted test call to the voice agent (extension 7000) without a phone:
# a recorded caller asks about ACC-KE-1001 / PAY-NOTOKEN-002 and accepts a support case.
# The call recording is saved to ./test-call.wav. Takes about 90 seconds.
#
# Requires the voice stack: docker compose --profile voice up --build -d
# For the transcript in the logs, start it with VOICE_LOG_LEVEL=DEBUG.
set -eu
cd "$(dirname "$0")/.."

calls_ended() { docker compose logs voice-bridge 2>/dev/null | grep -c "Call ended" || true; }

before=$(calls_ended)
docker compose exec -T asterisk rm -f /tmp/test-call.wav
docker compose exec -T asterisk asterisk -rx "channel originate Local/7000@atlas extension caller@test-call" >/dev/null
echo "Test call placed. Waiting for it to finish (about 90 s)..."

elapsed=0
while [ "$(calls_ended)" -le "$before" ]; do
  if [ "$elapsed" -ge 150 ]; then
    echo "The call did not finish within 150 s; check: docker compose logs voice-bridge" >&2
    exit 1
  fi
  sleep 3
  elapsed=$((elapsed + 3))
done
sleep 2

docker compose cp asterisk:/tmp/test-call.wav ./test-call.wav >/dev/null 2>&1 \
  && echo "Recording saved to ./test-call.wav"
echo
docker compose logs --no-log-prefix voice-bridge 2>&1 | awk -v n="$before" '/Call started/{c++} c>n' \
  | sed -E 's/^[0-9:.]+ +//'
