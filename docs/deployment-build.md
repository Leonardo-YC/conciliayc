# Deployment and build provenance / Procedencia del despliegue y build

[Documentation / Documentación](README.md) · [Live site / Sitio](https://conciliayc.duckdns.org/)

## English

The public V1 deployment was accepted on 12 December 2026 (Peru time). OCI AMD Micro runs Oracle Linux 9, the Java application and Caddy; Oracle Autonomous AI Database 26ai provides the isolated DEMO schema through JDBC Thin, JKS and mutual TLS. The backend listens only on loopback. Caddy serves the static Angular build and proxies the same-origin API. Secrets remain outside the repository. The public endpoint is managed Oracle, restricted by ACL and mTLS; it is not a private Oracle listener hosted on the VM.

Build inputs reconciled for E13.6: POM parent 4.1.3, Tomcat override 11.0.30, Hibernate override 7.4.18.Final; resolved Framework 7.0.11, JDBC 23.26.4.0.0, Validator 9.1.6.Final, Hikari 7.0.2, Jackson 2.21.8/3.1.8, Logback 1.5.38, Springdoc 3.2.0. Use an isolated build environment and verified cache; the accepted historical npm installation verified 453 tarballs by integrity, ran offline with lifecycle scripts disabled and did not run Node/npm on OCI. Do not omit these mitigations when reproducing the hosted artifact. The Angular lock incorporates cross-spawn 7.1.2 instead of 7.0.6; root package declarations remain unchanged. Exact approved configuration bytes are versioned. The Java deployed runtime used a verified product classpath and a separately compiled `DemoController` correction, now in source; it was not a fresh binary produced from the final commit. No binary-equivalence claim is made.

### Public Angular build

From `frontend/` in an isolated checkout with Node 24.22.3 and npm 11.19.1, when downloads are authorized:

```powershell
# Use the verified isolated npm cache; no lifecycle scripts.
npm ci --offline --ignore-scripts --include=dev --no-audit --no-fund
npm run build -- --configuration production
node scripts/prepare-public-csp.mjs
```

Do not proceed if a command fails. The script reproduces only the exact accepted historical correction: removes `media="print"` and the inline `onload` from the generated CSS link in `index.html`. It verifies the complete 19-file manifest, requiring the original historical index hash or the exact corrected hash. It rejects any different build, rather than relaxing CSP. The accepted build has 19 files; the other 18 were unchanged by this correction. Output: `dist/conciliayc-frontend/browser`. A different output requires review and its own build manifest; do not deploy automatically. No compilation was repeated during final source reconciliation.

Historical index SHA-256 before: `4099C271B341A7851C595A6842F6DF3ED5B9278639EB109A510D5DA1F15603FD`; corrected: `B76F6D3D78E2E6E4153F3F2E8C2B9376CAD225899C6E474C2335F9EA30B8D569`.

### Caddy

See [versioned build recipe](../deployment/caddy/README.md). Locally compiled Caddy 2.11.9-based binary with Go 1.27.5; no claim of an upstream signature on that binary. Keep the accepted npm and JOSE mitigations, do not expose the administration API or weaken CSP to accommodate another build. Private deployment configs, credentials and binary evidence are intentionally excluded.

## Español

La publicación V1 fue aceptada el 12/12/2026 (Perú). OCI AMD Micro ejecuta Oracle Linux 9, Java y Caddy; Oracle Autonomous AI Database 26ai aloja el esquema DEMO independiente mediante JDBC Thin, JKS y mTLS. El backend escucha únicamente en loopback. Caddy sirve Angular y reenvía la API del mismo origen. El endpoint Oracle es gestionado, restringido mediante ACL y mTLS; no es un listener Oracle privado instalado en la VM. Los secretos no forman parte de Git.

Se reconcilian las entradas exactas del POM (parent 4.1.3, Tomcat 11.0.30, Hibernate 7.4.18.Final) y lock Angular (cross-spawn 7.1.2, antes 7.0.6; declaraciones raíz intactas). Las versiones resueltas figuran arriba. El runtime desplegado utilizó classpath productivo y el correctivo `DemoController` compilado de forma aislada, cuya fuente ya está publicada. No equivale a un binario reconstruido desde el commit final.

Para build público aislado, utilizar los comandos de la sección anterior. El manifiesto `frontend/scripts/public-build.sha256` verifica los 19 archivos. El postprocesado CSP elimina exclusivamente el atributo `media="print"` y el handler `onload` del enlace CSS generado, verificando hashes antes y después. Rechaza otro build; no cambia el `index.html` fuente ni relaja CSP. El build aceptado tiene 19 archivos, 18 preservados. Los hashes históricos constan arriba. No se repitió la compilación durante E13.6. Caddy conserva [receta y módulos](../deployment/caddy/README.md) de la compilación local, sin distribuir binarios ni afirmar firma upstream. Mantener mitigaciones npm y JOSE. No publicar expedientes ni configuración privada.

## Acceptance scope / Alcance de aceptación

See [security EN](en/security.md), [seguridad ES](es/seguridad.md), [testing EN](en/testing.md), [pruebas ES](es/pruebas.md). Source reconciliation is not a new deployment, comprehensive security assessment, disaster-recovery exercise or bit-identical rebuild. / La reconciliación de fuentes no constituye nuevo despliegue, auditoría exhaustiva, restauración ni reconstrucción binaria idéntica.
