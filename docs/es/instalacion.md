# Instalación y ejecución reproducible

[Índice](../README.md) · [English](../en/installation.md)


> Guía para un entorno nuevo y datos exclusivamente sintéticos. No reinstalar un esquema existente que ya funciona. No usar APP/TEST existentes como DEMO. Verificar versión, licencias y recursos antes de instalar; no actualizar por defecto.

## 1. Requisitos

Java 21 (validado 21.0.13), Maven 3.9.16, Oracle Free 23.26.3 con SQL*Plus, Node 24.22.3/npm 11.19.1, Angular mediante `frontend/package-lock.json`. Git y navegador moderno. Windows PowerShell 5.1 x64 para los ejemplos; Linux de publicación deberá validar equivalencias. La DB debe estar OPEN, PDB READ WRITE, listener privado. Los puertos locales son 1521 (Oracle), 8080 (backend) y 4200 (desarrollo Angular).

```powershell
java -version
mvn -version
node --version
npm --version
sqlplus -v
```

No imprimir credenciales. Si Oracle no responde, comprobar estado de instancia y listener antes de tocar parámetros; ORA-12514 no implica contraseña errónea. En Windows verificar servicios sin reiniciar por rutina. No cambiar firewall ni LOCAL_LISTENER para esta guía.

## 2. Base de datos

Seguir [base de datos](base-de-datos.md) para preparar un esquema nuevo, verificar identidad y aplicar DDL. No reinstalar un entorno acreditado.

## 3. Dependencias y compilación

En un checkout nuevo, instalar las dependencias del frontend desde el lockfile cuando esté permitido el acceso a red. En una instalación existente, reutilizar las dependencias compatibles y Maven offline cuando sea posible.

```powershell
Set-Location frontend
npm ci                 # Entorno nuevo; usar el lockfile
npm run build -- --configuration production,local
npm run build -- --configuration production
Set-Location ../backend
mvn -DskipTests package # Compilación en equipo nuevo, no dispara pruebas
```

Usar `mvn -o -DskipTests package` cuando la caché requerida ya exista. No usar perfil Maven `oracle-it-manual` contra esquemas ocupados ni `verify` con integración Oracle activa. `package` compila las fuentes de prueba aun con `-DskipTests`; mantener las fuentes temporales de validación fuera del árbol compilable. Utilizar un checkout completo del repositorio.

## 4. Modalidad local

En una terminal dedicada, verificar que no haya perfiles ni variables Spring heredados que sustituyan el datasource. `DB_URL`, `DB_USER`, `DB_PASSWORD` son obligatorios; `CORS_ORIGIN` por defecto `http://localhost:4200`. Ejemplo desde `backend/`, ajustando URL/usuario al esquema local propio verificado:

```powershell
$env:DB_URL='jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1'
$env:DB_USER='CONCILIAYC_APP'
$pw=Read-Host 'Clave del esquema local propio' -AsSecureString
$env:DB_PASSWORD=(New-Object System.Management.Automation.PSCredential('local',$pw)).GetNetworkCredential().Password
$env:CORS_ORIGIN='http://localhost:4200'
$env:C01_OPENAPI_ENABLED='false'
mvn spring-boot:run
```

No activar `public-demo` junto con otros perfiles. Confirmar listener local y configuración efectiva antes de enviar archivos. En otra terminal, desde `frontend/`, `npm start` y abrir `http://localhost:4200/`. La API local admite CSV propios sintéticos. Swagger/OpenAPI solo local y por activación temporal de `C01_OPENAPI_ENABLED=true`; consultar `/v3/api-docs` o `/swagger-ui.html`. No publicar estos endpoints.

## 5. Modalidad pública (requisitos de despliegue)

La [plantilla raíz](../../.env.example) documenta nombres, no carga variables. Establecerlas en el proceso o almacén de secretos del despliegue, nunca en Git. Usar perfil único `public-demo`, `DEMO_DB_URL`, `DEMO_DB_USER=CONCILIAYC_DEMO`, `DEMO_DB_PASSWORD`, `DEMO_DB_UNIQUE_NAME`, `DEMO_PDB`, `DEMO_SERVER_HOST` exactos del destino real. `DEMO_ORIGIN` debe ser un origen HTTPS sin ruta, barra final, credenciales ni query. `DEMO_SECRET_HEX`: 64 caracteres hexadecimales (32 bytes aleatorios); secreto estable protegido fuera de Git. Rotarlo invalida sesiones anteriores. No imprimirlo. `DEMO_WRITES_ENABLED=false` por defecto desactiva creación y retención; mantener así hasta que el entorno de destino cumpla los requisitos de seguridad e integración. Las escrituras se habilitaron únicamente para validación local controlada.

Ejemplo de generación en memoria PowerShell, no guardar ni compartir su salida:

```powershell
$bytes=New-Object byte[] 32
$rng=[System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes); $rng.Dispose()
$env:DEMO_SECRET_HEX=[BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant()
[Array]::Clear($bytes,0,$bytes.Length)
```

Establecer `SPRING_PROFILES_ACTIVE=public-demo` en el proceso dedicado del backend. Introducir la contraseña DEMO con `Read-Host -AsSecureString` y PSCredential como en la modalidad local, asignando `DEMO_DB_PASSWORD`. Configurar destino y origen HTTPS con valores verificados del entorno. Ejecutar `mvn -o -DskipTests spring-boot:run` si existen plugin y caché, o `java -jar` con el artefacto compilado y el mismo entorno verificado.

El arranque debe comprobar perfil único, usuario/esquema, PDB, DB unique name, host, ausencia de proxy Oracle, puerta y ausencia de conciliaciones sin propietario. Spring: loopback 127.0.0.1, `server.forward-headers-strategy=none`, DDL none, SQL init never. No heredar overrides de datasource; proteger configuración externa. Deshabilitar documentación y logs sensibles públicos.

Frontend: `npm run build -- --configuration production` (API relativa). Servir `dist/conciliayc-frontend/browser` mediante proxy HTTPS de mismo origen. Reglas indispensables: backend y Oracle no accesibles externamente, sobrescribir (no confiar en cliente) `X-C01-Proto: https` y `X-C01-Client-IP` con IP real confiable, limitar tamaño/tiempo de solicitudes, no cachear API, enrutar `/api/v1` al backend sin fallback SPA; resto rutas SPA a index.html, recursos inexistentes devuelven 404. Mantener Origin y cookies de la solicitud; evitar registros de tokens, cookies, cabeceras o payloads. No dirigir proxy público al perfil local. Verificar origen/certificado y aislamiento real antes de habilitar escrituras.

No instalar certificados de prueba globalmente. Los auxiliares de validación HTTPS local, certificados de prueba, perfiles de navegador y evidencias privadas de prueba no forman parte de la aplicación distribuida. El despliegue definitivo requiere verificar disponibilidad gratuita, compatibilidad Oracle, recursos, HTTPS y límites de proveedor; no se ha contratado hosting.

## 6. Escenario y verificación

CSV oficiales en `frontend/public/ejemplos/`; conservar UTF-8 sin BOM, LF y LF final. Ver hashes en [API](api.md). En DEMO, revisar vista previa/descargar antes de ejecutar manualmente. POST devuelve 201 y Location; consultar resultados con la misma sesión. Esperado 11 registros, 9 resultados y ocho categorías. No reenviar si el resultado es incierto. No utilizar archivos reales.

Al finalizar, detener servidores propios y retirar variables sensibles de la sesión (o cerrar la terminal). No detener servicios globales ni borrar datos. No reinstalar esquemas existentes ni crear datos adicionales solo para repetir esta guía. La reproducibilidad desde un checkout público limpio aún debe verificarse.
