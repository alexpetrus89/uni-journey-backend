{{/* What every container of ours gives up: the "restricted" Pod Security Standard plus a read-only disk */}}
{{- define "uj.containerSecurity" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
capabilities: { drop: [ALL] }
{{- end }}

{{/* user, group: numbers fixed by the image */}}
{{- define "uj.podSecurity" -}}
runAsNonRoot: true
runAsUser: {{ .user }}
runAsGroup: {{ .group }}
fsGroup: {{ .group }}
seccompProfile: { type: RuntimeDefault }
{{- end }}

{{- define "uj.labels" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/part-of: unijourney
app.kubernetes.io/managed-by: {{ .root.Release.Service }}
helm.sh/chart: {{ .root.Chart.Name }}-{{ .root.Chart.Version }}
{{- end }}
