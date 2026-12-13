# Caddy build recipe / Receta de construcción

This directory preserves the exact Go source and module inputs recorded for the Caddy 2.11.9-based binary built locally for the portfolio deployment (Go 1.27.5, standard modules, selected dependency updates). It is **not** an official signed Caddy release binary. The root MIT license applies to ConciliaYC; `main.go` is upstream Apache-2.0 code (see its copyright header and [LICENSE](LICENSE)). Dependencies retain their respective licenses.

Esta carpeta conserva las entradas Go exactas del binario basado en Caddy 2.11.9, compilado localmente con Go 1.27.5, módulos estándar y actualizaciones focalizadas. **No** es un binario oficial firmado por Caddy. La licencia MIT raíz corresponde a ConciliaYC; `main.go` conserva autoría y licencia Apache-2.0. Las dependencias conservan sus licencias respectivas.

Historical Linux build recipe (from this directory, PowerShell; Go 1.27.5 installed, dedicated environment, downloads explicitly allowed):

```powershell
$env:GOENV='off'; $env:GOWORK='off'; $env:GOTOOLCHAIN='local'
$env:GOPROXY='https://proxy.golang.org'; $env:GOSUMDB='sum.golang.org'
$env:GOVCS='*:off'; $env:GOTELEMETRY='off'; $env:GO111MODULE='on'
$env:CGO_ENABLED='0'; $env:GOOS='linux'; $env:GOARCH='amd64'; $env:GOAMD64='v1'
go mod download
go mod verify
go build -trimpath -mod=readonly -buildvcs=false -tags nobadger,nomysql,nopgx -o caddy-linux-amd64 .
go version -m ./caddy-linux-amd64
Get-FileHash ./caddy-linux-amd64 -Algorithm SHA256
```

Stop if inputs change or any command fails. Historical expected Linux artifact SHA-256: `8B76E2EF40A275AB2CB2A70263A52B337E502EAE3BDD3CAAA3EB35842D3F1A9D` (72,522,622 bytes). No binary is distributed here; a newly built binary has not been independently compared byte-for-byte at E13.6. Do not deploy it based on this recipe alone. Check current advisories and effective module graph before replacing any deployed binary. Existing residual JOSE risk is accepted for the restricted configuration: external CA, no internal CA/ACME server, no user-controlled JWT/JWE/JWK processing, no on-demand TLS or admin API exposure. Do not broaden that scope.

Detenerse ante fallos o cambios de entradas. No se ha recompilado ni comparado un binario nuevo en E13.6. No instalarlo por seguir esta receta. La reserva JOSE exige mantener la configuración restringida indicada y reexaminar los avisos antes de sustituir Caddy.
