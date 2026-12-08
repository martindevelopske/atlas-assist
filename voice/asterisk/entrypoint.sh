#!/bin/sh
# Render the config templates from environment variables, then run Asterisk in the foreground.
set -eu

: "${SIP_PASSWORD:?SIP_PASSWORD must be set (see .env.example)}"
VOICE_BRIDGE_ADDRESS="${VOICE_BRIDGE_ADDRESS:-voice-bridge:9092}"

# When VOICE_HOST_IP is set, phones on the LAN are told to send audio to the host
# (whose published ports forward to this container) instead of the container's own IP.
if [ -n "${VOICE_HOST_IP:-}" ]; then
  EXTERNAL_ADDRESSES="external_media_address=${VOICE_HOST_IP}
external_signaling_address=${VOICE_HOST_IP}"
else
  EXTERNAL_ADDRESSES=""
fi
LOCAL_NET="${VOICE_DOCKER_SUBNET:-10.250.250.0/24}"
export SIP_PASSWORD VOICE_BRIDGE_ADDRESS EXTERNAL_ADDRESSES LOCAL_NET

for template in /etc/asterisk-templates/*; do
  envsubst '${SIP_PASSWORD} ${VOICE_BRIDGE_ADDRESS} ${EXTERNAL_ADDRESSES} ${LOCAL_NET}' \
    < "$template" > "/etc/asterisk/$(basename "$template")"
done

exec asterisk -f -vvv
