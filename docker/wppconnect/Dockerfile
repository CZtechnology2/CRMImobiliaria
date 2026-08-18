# Baseado no Dockerfile oficial do wppconnect-server (github.com/wppconnect-team/
# wppconnect-server/blob/main/Dockerfile), com um passo a mais: sobrescreve
# src/config.ts pela nossa versão (./config.ts, neste mesmo diretório) ANTES
# do `yarn build` compilar para dist/. Montar config.ts como *volume* em
# runtime NÃO funciona — o servidor roda a partir do dist/config.js
# pré-compilado e nunca relê o .ts depois do build (foi assim que descobrimos
# isso: SECRET_KEY via variável de ambiente era ignorado silenciosamente, o
# servidor sempre respondia com a secretKey padrão do repositório).
FROM node:22.22.2-alpine AS base
WORKDIR /usr/src/wpp-server
ENV PUPPETEER_SKIP_CHROMIUM_DOWNLOAD=true

RUN apk update && \
    apk add --no-cache \
    git \
    vips \
    vips-dev \
    fftw-dev \
    gcc \
    g++ \
    make \
    libc6-compat \
    pkgconfig \
    python3 \
    && rm -rf /var/cache/apk/*

RUN git clone --depth 1 https://github.com/wppconnect-team/wppconnect-server.git .

RUN corepack enable && \
    corepack prepare yarn@4.14.1 --activate

RUN yarn install --immutable

FROM base AS build
WORKDIR /usr/src/wpp-server
COPY config.ts ./src/config.ts
RUN yarn build

FROM build AS runtime
WORKDIR /usr/src/wpp-server/

RUN apk add --no-cache \
    chromium \
    vips \
    fftw

EXPOSE 21465
ENTRYPOINT ["node", "dist/server.js"]
