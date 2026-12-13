# Tahap 1: build pakai JDK
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
# Kalau diunggah dari Windows: buang akhir baris CRLF dan kembalikan izin eksekusinya
RUN sed -i "s/\r$//" gradlew && chmod +x gradlew
# Download dependency dulu supaya di-cache Docker (tidak diulang kalau cuma kode yang berubah)
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src ./src
RUN ./gradlew --no-daemon installDist

# Tahap 2: image akhir cuma berisi JRE + hasil build
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system sempat
# --chown: tanpa ini jar milik root dengan izin 600 dan tidak bisa dibaca user sempat
COPY --from=build --chown=sempat:sempat /src/build/install/sempat-server ./
# Folder foto dibuat dulu dengan pemilik sempat, supaya volume foto-data ikut bisa ditulis.
RUN mkdir -p /data/foto && chown sempat:sempat /data/foto
USER sempat
EXPOSE 8080
CMD ["./bin/sempat-server"]
