FROM maven:3.9-amazoncorretto-21-debian

WORKDIR /app

ENV CHROME_BIN=/usr/bin/chromium \
    CHROMEDRIVER_PATH=/usr/bin/chromedriver

RUN apt-get update \
    && apt-get install -y --no-install-recommends chromium chromium-driver fonts-liberation \
    && rm -rf /var/lib/apt/lists/*

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q test -Dcucumber.filter.tags=@preparar-imagen && rm -rf reports target

CMD ["sh", "-c", "mvn -B test; estado=$?; chown -R $(stat -c '%u:%g' /app) /app/reports /app/target /app/.self-healing 2>/dev/null; exit $estado"]
