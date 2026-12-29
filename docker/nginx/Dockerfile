# Our nginx with its configuration inside, for Kubernetes (deploy/chart). Compose mounts the same files
# on the official image instead, to try a change without a build.
# One image = one configuration: what runs is what was scanned and signed, and going back means the
# previous digest. A ConfigMap would have been a copy of these files to keep in step.
# Pinned by digest, kept fresh by Dependabot, like the backend's Dockerfile.
FROM nginx:1.31-alpine@sha256:25a0ee122bb000ec1286aa01f6dd34c8e01fb1a2c730e723398c513093cdc2c8
RUN rm /etc/nginx/conf.d/default.conf
COPY nginx.conf proxy-headers.conf security-headers.conf tls.conf /etc/nginx/
COPY templates/ /etc/nginx/templates/
# nginx's user in the official image: no root, no privileged ports needed in a pod (deploy/chart)
USER 101:101
EXPOSE 80 443
