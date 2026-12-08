# Asterisk for the voice bonus. Ubuntu's package is published for amd64 and arm64,
# so this also builds on Apple Silicon.
FROM ubuntu:24.04

RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends asterisk gettext-base \
    && rm -rf /var/lib/apt/lists/*

COPY config/ /etc/asterisk-templates/
# Scripted caller for voice/test-call.sh (8 kHz signed linear audio)
COPY test/test-caller.sln /opt/atlas/test-caller.sln
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

EXPOSE 5060/udp 10000-10049/udp
ENTRYPOINT ["/entrypoint.sh"]
