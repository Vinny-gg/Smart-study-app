FROM maven:3.9.9-eclipse-temurin-17

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        libgtk-3-0 \
        libgl1 \
        libx11-6 \
        libxext6 \
        libxi6 \
        libxrender1 \
        libxrandr2 \
        libxinerama1 \
        libxtst6 \
        websockify \
        x11vnc \
        xvfb \
    && rm -rf /var/lib/apt/lists/*

RUN mkdir -p /usr/share/novnc \
    && curl -fsSL https://github.com/novnc/noVNC/archive/refs/tags/v1.5.0.tar.gz \
        | tar -xz --strip-components=1 -C /usr/share/novnc

WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
COPY docker/entrypoint.sh /usr/local/bin/smart-study-entrypoint
RUN chmod +x /usr/local/bin/smart-study-entrypoint
RUN mvn -B -q verify

ENV SMART_STUDY_DB_PATH=/data/smartstudy.db
VOLUME ["/data"]

EXPOSE 6080

ENTRYPOINT ["/usr/local/bin/smart-study-entrypoint"]
