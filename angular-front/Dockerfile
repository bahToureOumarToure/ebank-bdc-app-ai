# Étape 1 : build de production Angular 22 avec Node 22 LTS.
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Normalise en LF pour rester insensible aux fins de ligne CRLF lors d'un build depuis Windows.
RUN tr -d '\r' < docker/40-ebank-env.sh > /tmp/40-ebank-env.sh \
    && npm run build

# Étape 2 : serveur Nginx non-root (UID 101) sur le port 8080.
FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build --chmod=755 /tmp/40-ebank-env.sh /docker-entrypoint.d/40-ebank-env.sh
COPY --from=build /app/dist/angular-front/browser /usr/share/nginx/html
EXPOSE 8080
