{{/* "restricted" Pod Security Standard plus a read-only disk (the same as deploy/chart) */}}
{{- define "data.containerSecurity" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
capabilities: { drop: [ALL] }
{{- end }}

{{/* user, group: those of the image */}}
{{- define "data.podSecurity" -}}
runAsNonRoot: true
runAsUser: {{ .user }}
runAsGroup: {{ .group }}
fsGroup: {{ .group }}
# only while the disk is new. At every start it would open the files to the group, and RabbitMQ refuses a cookie
# that others can read
fsGroupChangePolicy: OnRootMismatch
seccompProfile: { type: RuntimeDefault }
{{- end }}

{{/* A new certificate in the Secret: Reloader restarts the workload, which reads it again */}}
{{- define "data.reload" -}}
secret.reloader.stakater.com/reload: {{ . }}
{{- end }}

{{/*
Runs before the service: shows Vault the pod's identity, writes the service's secrets in memory and ends.
Until Vault is there, open and knows this environment, it tries again: that is how everything waits for a person
to unseal Vault after a restart and then starts by itself.
*/}}
{{- define "data.vaultAgent" -}}
- name: secrets
  image: {{ .root.Values.vault.image }}
  command: [vault, agent, -config=/vault/config/{{ .name }}.hcl]
  env:
    - { name: VAULT_KV, value: {{ printf "kv-%s" .root.Release.Namespace }} }
    - { name: HOME, value: /tmp }
  securityContext: {{- include "data.containerSecurity" . | nindent 4 }}
  resources: { requests: { cpu: 10m, memory: 64Mi }, limits: { memory: 64Mi } }
  volumeMounts:
    - { name: vault-config, mountPath: /vault/config }
    - { name: vault-ca, mountPath: /vault/ca }
    - { name: vault-token, mountPath: /vault/token }
    - { name: secrets, mountPath: /secrets }
    - { name: agent-tmp, mountPath: /tmp }
{{- end }}

{{- define "data.vaultVolumes" -}}
- { name: vault-config, configMap: { name: vault-agent } }
# written by deploy/platform/vault.ps1
- { name: vault-ca, configMap: { name: vault-ca } }
# a token good for Vault only, for ten minutes
- name: vault-token
  projected:
    defaultMode: 0440
    sources: [{ serviceAccountToken: { audience: vault, expirationSeconds: 600, path: token } }]
# memory, never a disk
- { name: secrets, emptyDir: { medium: Memory, sizeLimit: 1Mi } }
- { name: agent-tmp, emptyDir: { medium: Memory, sizeLimit: 8Mi } }
{{- end }}
