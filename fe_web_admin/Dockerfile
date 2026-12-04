# Stage 1: Build Vue.js
FROM node:20-alpine AS build
WORKDIR /app

# Build arguments for Vite environment variables (VITE_ prefix required)
ARG VITE_SPRING_PROTOCOL
ARG VITE_SPRING_HOST
ARG VITE_SPRING_PORT
ARG VITE_SPRING_API_PREFIX
ARG VITE_SPRING_BASE_URL
ARG VITE_NODEJS_PROTOCOL
ARG VITE_NODEJS_HOST
ARG VITE_NODEJS_PORT
ARG VITE_NODEJS_API_PREFIX
ARG VITE_REQUEST_TIMEOUT_MS

# Make them available as environment variables for Vite build
ENV VITE_SPRING_PROTOCOL=${VITE_SPRING_PROTOCOL} \
    VITE_SPRING_HOST=${VITE_SPRING_HOST} \
    VITE_SPRING_PORT=${VITE_SPRING_PORT} \
    VITE_SPRING_API_PREFIX=${VITE_SPRING_API_PREFIX} \
    VITE_SPRING_BASE_URL=${VITE_SPRING_BASE_URL} \
    VITE_NODEJS_PROTOCOL=${VITE_NODEJS_PROTOCOL} \
    VITE_NODEJS_HOST=${VITE_NODEJS_HOST} \
    VITE_NODEJS_PORT=${VITE_NODEJS_PORT} \
    VITE_NODEJS_API_PREFIX=${VITE_NODEJS_API_PREFIX} \
    VITE_REQUEST_TIMEOUT_MS=${VITE_REQUEST_TIMEOUT_MS}

COPY package*.json ./
RUN npm install --legacy-peer-deps
COPY . .
RUN npm run build

# Stage 2: Serve với Nginx
FROM nginx:alpine
# Copy file cấu hình tùy chỉnh
COPY nginx.conf /etc/nginx/nginx.conf
# Copy file build từ stage 1
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 5374
CMD ["nginx", "-g", "daemon off;"]