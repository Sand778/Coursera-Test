FROM node:22-alpine
WORKDIR /app
COPY server.mjs prices.json package.json ./
ENV DATA=/data
VOLUME /data
USER node
EXPOSE 8787
CMD ["node", "server.mjs"]
