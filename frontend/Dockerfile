# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY frontend/ ./
RUN npm run build

FROM node:22-alpine
ENV NODE_ENV=production \
    PORT=8088 \
    API_TARGET=http://gateway-service:8080
WORKDIR /app
COPY --from=build /app/dist ./dist
COPY frontend/server.mjs ./server.mjs
USER node
EXPOSE 8088
HEALTHCHECK --interval=15s --timeout=5s --start-period=20s --retries=5 \
    CMD node -e "fetch('http://127.0.0.1:8088/').then((response) => { if (!response.ok) process.exit(1); }).catch(() => process.exit(1))"
ENTRYPOINT ["node", "server.mjs"]
