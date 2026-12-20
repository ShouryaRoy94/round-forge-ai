FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.28-alpine
ENV PORT=80 \
    BACKEND_URL=http://backend:8080 \
    NGINX_ENVSUBST_FILTER="PORT|BACKEND_URL"
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/round-forge/browser /usr/share/nginx/html
EXPOSE 80
