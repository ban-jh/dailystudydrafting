# user-web 이미지. 빌드 컨텍스트: 저장소 루트 (shared 와 infra/nginx 를 함께 쓰기 때문)
FROM node:24-alpine AS build
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
COPY frontend/shared/package.json shared/
COPY frontend/user-web/package.json user-web/
COPY frontend/admin-web/package.json admin-web/
RUN npm ci --no-audit --no-fund
COPY frontend/shared shared
COPY frontend/user-web user-web
RUN npm run build -w user-web

FROM nginx:1.29-alpine
COPY infra/nginx/user-web.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/user-web/dist /usr/share/nginx/html
EXPOSE 80
