FROM maven:3.9.11-eclipse-temurin-17 AS backend-build
WORKDIR /src

COPY pom.xml ./
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn package

FROM eclipse-temurin:17-jre-jammy AS runtime
WORKDIR /app

RUN apt-get update \
    && apt-get install --yes --no-install-recommends \
        ca-certificates \
        curl \
        fonts-dejavu-core \
        fonts-liberation \
        fontconfig \
    && rm -rf /var/lib/apt/lists/*

RUN groupadd --gid 1654 gridjs \
    && useradd --uid 1654 --gid gridjs --create-home gridjs \
    && mkdir -p /app/workbooks /app/grid_cache \
    && chown -R gridjs:gridjs /app

# The sample workbook travels inside the jar and is unpacked into /app/workbooks on startup.
COPY --from=backend-build --chown=gridjs:gridjs /src/target/*.jar /app/app.jar

ENV GRIDJS_WORKBOOK_DIR=/app/workbooks \
    GRIDJS_CACHE_DIR=/app/grid_cache \
    ASPOSE_LICENSE_PATH=/app/license

EXPOSE 8080
VOLUME ["/app/grid_cache"]

USER gridjs

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
    CMD curl --fail --silent --show-error http://localhost:8080/health || exit 1

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
