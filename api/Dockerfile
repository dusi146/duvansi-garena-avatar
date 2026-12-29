FROM rust:1.88-slim AS builder

WORKDIR /app
COPY Cargo.toml Cargo.lock ./
COPY src ./src
COPY vendor ./vendor
COPY tests ./tests
COPY android/app/src/main/res/drawable-nodpi ./android/app/src/main/res/drawable-nodpi
COPY api ./api

WORKDIR /app/api
RUN cargo build --release

FROM debian:bookworm-slim
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates && rm -rf /var/lib/apt/lists/*
COPY --from=builder /app/api/target/release/change-avt-liqi-api /usr/local/bin/change-avt-liqi-api

ENV HOST=0.0.0.0
ENV PORT=8080
EXPOSE 8080

CMD ["/usr/local/bin/change-avt-liqi-api"]
