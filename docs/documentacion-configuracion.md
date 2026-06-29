---
title: "Documentación de configuración - Sistema de Gestión de Guías de Despacho"
subtitle: "Solución Cloud Native: API Gateway (AWS) + Azure AD B2C + Spring Boot + S3"
author: "Integrantes del grupo: ____________________"
date: "Junio 2026"
---

# 1. Introducción

Este documento describe **paso a paso** la configuración de los componentes cloud necesarios para securitizar y exponer el backend Spring Boot del *Sistema de Gestión de Pedidos y Generación de Guías de Despacho* de una empresa transportista.

Componentes documentados:

1. **Azure AD B2C** (identidad como servicio - IDaaS): registro de aplicaciones, creación de los 2 roles y emisión de tokens.
2. **AWS API Gateway** (API Manager): registro y securitización de todos los endpoints.
3. **AWS S3**: almacenamiento de las guías generadas.
4. **AWS EC2 + Docker**: despliegue del backend.
5. **Evidencia en Postman**: pruebas de cada endpoint.

> **Nota:** los recuadros `[ CAPTURA: ... ]` indican dónde debes pegar la captura de pantalla correspondiente como evidencia.

---

# 2. Arquitectura general

```
Cliente (Postman)
   │  Bearer JWT (Azure AD B2C)
   ▼
AWS API Gateway  ──HTTP──▶  EC2 (Docker: Spring Boot + Spring Security)  ──▶  S3
                                         │
                                         ▼  valida firma/issuer/audiencia
                                   Azure AD B2C (JWKS)
```

| Requisito del caso | Componente que lo cumple |
|--------------------|--------------------------|
| Endpoints registrados y securitizados en API Gateway | AWS API Gateway + Authorizer JWT |
| Autenticación del backend y del gateway con Azure AD | Azure AD B2C (OAuth2/OIDC) |
| 2 roles (descargar vs. resto) | App Roles en Azure + Spring Security |
| Docker para desarrollo y despliegue | Dockerfile + docker-compose en EC2 |
| Subir/Descargar guías | AWS S3 (AWS SDK v2) |

---

# 3. Configuración de Azure AD B2C (IDaaS)

## 3.1. Crear el tenant de Azure AD B2C

1. Ingresa al [Portal de Azure](https://portal.azure.com).
2. Busca **Azure AD B2C** → **Create a B2C tenant**.
3. Completa: *Organization name* (ej. `TransportesGuias`), *Initial domain name* (ej. `transportesguias`), país y suscripción.
4. Espera a que se cree y selecciona **Switch directory** para entrar al tenant B2C.

`[ CAPTURA: Tenant de Azure AD B2C creado ]`

## 3.2. Registrar la aplicación (API backend)

1. En el tenant B2C → **App registrations** → **New registration**.
2. Nombre: `guias-despacho-api`.
3. *Supported account types*: **Accounts in any identity provider or organizational directory (B2C)**.
4. *Redirect URI*: tipo **Web** → `https://jwt.ms` (útil para pruebas) y/o la URL de tu app.
5. Clic en **Register**.
6. Anota el **Application (client) ID** y el **Directory (tenant) ID** → se usarán como `AZURE_B2C_AUDIENCE` e issuer.

`[ CAPTURA: App registration con Application (client) ID visible ]`

## 3.3. Exponer una API (scope) — opcional pero recomendado

1. En la app registrada → **Expose an API** → **Add a scope**.
2. Acepta el *Application ID URI* propuesto (`api://<client-id>`).
3. Crea un scope, ej. `Guias.Acceso`, con consentimiento de administrador.

`[ CAPTURA: Scope expuesto ]`

## 3.4. Crear los 2 ROLES (App Roles)

El caso exige **dos roles**: uno solo para **descargar** y otro para el **resto** de endpoints.

> **Importante:** en los registros de aplicación de **Azure AD B2C** NO aparece la hoja "App roles" del portal (a diferencia de Entra ID normal). Por eso los App Roles se crean **editando el Manifiesto** de la aplicación.

1. En la app registrada → menú izquierdo → **Manifiesto**.
2. Busca la propiedad `"appRoles": []` (suele estar vacía).
3. Reemplázala por el siguiente bloque (genera tus propios GUID con `uuidgen` o usa los del ejemplo):

```json
"appRoles": [
    {
        "allowedMemberTypes": [ "User" ],
        "description": "Permite solo descargar guías",
        "displayName": "Descargar Guías",
        "id": "58bf05ff-73bb-4d84-8a42-5ef49b8797b6",
        "isEnabled": true,
        "value": "Guias.Descargar"
    },
    {
        "allowedMemberTypes": [ "User" ],
        "description": "Permite crear, subir, modificar, eliminar y consultar guías",
        "displayName": "Gestionar Guías",
        "id": "34e8af97-3694-43f6-92d3-525fd7301f02",
        "isEnabled": true,
        "value": "Guias.Gestionar"
    }
]
```

> En el formato nuevo del manifiesto (Microsoft Graph) un `AppRole` NO debe incluir las propiedades `lang` ni `origin`; si las agregas, Azure mostrará el error "Expected property 'lang' is not present on resource of type 'AppRole'".

4. Haz clic en **Guardar (Save)**.

Los valores (`value`) `Guias.Descargar` y `Guias.Gestionar` **deben coincidir** con las variables `APP_ROLE_DESCARGAS` y `APP_ROLE_GESTOR` del backend.

`[ CAPTURA: Manifiesto con el array appRoles guardado ]`

> **Importante (B2C):** en Azure AD B2C los **tokens de los user flows NO incluyen el claim `roles`** que generan los App Roles (eso solo aplica a Entra ID corporativo). Por eso, para que el rol viaje dentro del JWT usamos un **atributo de usuario personalizado** llamado `Roles`, que el user flow incluye en el token como el claim `extension_Roles` (el backend ya lo interpreta). Los App Roles del manifiesto quedan creados como evidencia, pero el rol efectivo viaja por `extension_Roles`.

## 3.5. Crear el atributo de usuario personalizado `Roles`

1. En **Azure AD B2C** → **Atributos de usuario (User attributes)** → **+ Agregar**.
2. Nombre: `Roles` · Tipo de datos: **Cadena (String)**.
3. **Crear**.

`[ CAPTURA: Atributo personalizado Roles creado ]`

## 3.6. Crear el User Flow e incluir el claim `Roles`

1. En el tenant B2C → **User flows** → **New user flow**.
2. Selecciona **Sign up and sign in** → versión **Recommended**. Nombre: `B2C_1_signupsignin`.
3. *Identity providers:* **Email signup**.
4. **Atributos de usuario (Collect attribute):** marca **Email**, **Display Name** y **Roles**.
5. **Notificaciones de la aplicación (Application claims / Return claim):** marca **Email**, **Display Name**, **User's Object ID** y **Roles**.
6. **Create**.

`[ CAPTURA: User flow con el claim Roles incluido ]`

## 3.6.1. Crear los 2 usuarios de prueba con su rol

1. Abre el flujo → **Ejecutar flujo de usuario (Run user flow)** → **Registrarse ahora**.
2. Crea el **usuario gestor**: en el campo **Roles** escribe `Guias.Gestionar`.
3. Repite y crea el **usuario descargador**: en **Roles** escribe `Guias.Descargar`.

> Así tendrás un usuario "gestor" y un usuario "descargador" para las pruebas en Postman.

`[ CAPTURA: Usuarios de prueba creados con su valor de Roles ]`

## 3.7. Datos para el backend (variables de entorno)

Con lo anterior, completa el `.env` del proyecto:

```
AZURE_B2C_ISSUER_URI=https://<tenant>.b2clogin.com/<tenant-id>/v2.0/
AZURE_B2C_JWK_SET_URI=https://<tenant>.b2clogin.com/<tenant>.onmicrosoft.com/B2C_1_signupsignin/discovery/v2.0/keys
AZURE_B2C_AUDIENCE=<Application (client) ID>
APP_ROLE_DESCARGAS=Guias.Descargar
APP_ROLE_GESTOR=Guias.Gestionar
```

> Reemplaza `<tenant>`, `<tenant-id>` y el nombre del user flow según tu configuración.

## 3.8. Obtener un token JWT de prueba

Usa la URL de autorización del user flow (implicit/auth code) apuntando a `https://jwt.ms`:

```
https://<tenant>.b2clogin.com/<tenant>.onmicrosoft.com/B2C_1_signupsignin/oauth2/v2.0/authorize?
  client_id=<client-id>
  &response_type=token
  &redirect_uri=https://jwt.ms
  &scope=openid <client-id>
  &nonce=12345
```

Inicia sesión con el usuario; `jwt.ms` mostrará el token. Verifica que el claim **`extension_Roles`** contenga `Guias.Descargar` o `Guias.Gestionar` según el usuario.

`[ CAPTURA: Token en jwt.ms mostrando el claim extension_Roles ]`

---

# 4. Configuración de AWS S3

1. Ingresa a **AWS Academy / Consola AWS** → **S3** → **Create bucket**.
2. Nombre único, ej. `guias-despacho-bucket-<grupo>`. Región `us-east-1`.
3. Deja **Block all public access** activado (las guías no deben ser públicas).
4. **Create bucket**.
5. Anota el nombre del bucket → `AWS_S3_BUCKET`.

Credenciales en **AWS Academy**: menú **AWS Details** → **AWS CLI** → copia `aws_access_key_id`, `aws_secret_access_key` y `aws_session_token` al `.env`.

`[ CAPTURA: Bucket S3 creado ]`

---

# 5. Despliegue del backend con Docker en EC2

## 5.1. Lanzar la instancia EC2

1. **EC2** → **Launch instance** → Amazon Linux 2, tipo `t2.micro`.
2. Selecciona un **key pair** existente (para SSH).
3. **Security Group:** debes abrir el puerto **22** (SSH) y el **8080** (API).

### 5.1.1. Abrir el puerto 8080 en el Security Group

**Durante el lanzamiento** (sección *Network settings → Edit*):
- Mantén la regla **SSH** (puerto 22), *Source*: **My IP**.
- **Add security group rule:** *Type:* `Custom TCP`, *Port range:* `8080`, *Source type:* `Anywhere-IPv4` (`0.0.0.0/0`).

**O en una instancia ya creada:**
1. **EC2 → Instances** → selecciona la instancia.
2. Pestaña **Security** → clic en el **Security group** (`sg-...`).
3. **Inbound rules → Edit inbound rules → Add rule:**
   - *Type:* `Custom TCP`
   - *Port range:* `8080`
   - *Source:* `Anywhere-IPv4` → `0.0.0.0/0`
4. **Save rules**.

`[ CAPTURA: regla de entrada TCP 8080 en el Security Group ]`
`[ CAPTURA: Instancia EC2 en ejecución ]`

## 5.2. Instalar Docker y desplegar

```bash
sudo yum update -y
sudo yum install -y docker git
sudo service docker start
sudo usermod -aG docker ec2-user
# instalar docker compose plugin
sudo curl -SL https://github.com/docker/compose/releases/latest/download/docker-compose-linux-x86_64 \
  -o /usr/local/bin/docker-compose && sudo chmod +x /usr/local/bin/docker-compose

git clone <URL-DE-TU-REPO-GITHUB>
cd gestion-guias-despacho
cp .env.example .env   # completar con credenciales de AWS Academy y Azure
docker compose up --build -d
```

## 5.3. Verificar

```bash
curl http://localhost:8080/actuator/health   # debe responder {"status":"UP"}
```

`[ CAPTURA: Contenedor corriendo y health UP en la EC2 ]`

> **Importante:** una vez funcionando, **cambia las URLs** de prueba (en API Gateway y en Postman) a `http://<EC2-Public-DNS>:8080`.

---

# 6. Configuración de AWS API Gateway (API Manager)

Objetivo: registrar **todos** los endpoints y securitizarlos exigiendo el JWT de Azure AD B2C.

## 6.1. Crear la API

1. **API Gateway** → **Create API** → **REST API** → **Build**.
2. Nombre: `guias-despacho-api`. *Endpoint type:* Regional.

`[ CAPTURA: REST API creada ]`

## 6.2. Crear el recurso y los métodos

Crea el recurso `/api/guias` (y el sub-recurso `/{id}` con `/descargar` y `/subir`). Para cada uno:

1. **Actions** → **Create Resource** (marca *Proxy resource* si quieres simplificar: `/{proxy+}`).
2. **Create Method** y registra cada uno:

| Método | Recurso | Integración (HTTP Proxy) hacia EC2 |
|--------|---------|------------------------------------|
| POST   | `/api/guias` | `http://<EC2-DNS>:8080/api/guias` |
| POST   | `/api/guias/{id}/subir` | `http://<EC2-DNS>:8080/api/guias/{id}/subir` |
| GET    | `/api/guias/{id}/descargar` | `http://<EC2-DNS>:8080/api/guias/{id}/descargar` |
| PUT    | `/api/guias/{id}` | `http://<EC2-DNS>:8080/api/guias/{id}` |
| DELETE | `/api/guias/{id}` | `http://<EC2-DNS>:8080/api/guias/{id}` |
| GET    | `/api/guias` | `http://<EC2-DNS>:8080/api/guias` |

> *Integration type:* **HTTP** (o **HTTP Proxy**). Activa *Use HTTP Proxy integration* para pasar headers (incluido `Authorization`) directo al backend.

`[ CAPTURA: Todos los métodos/endpoints registrados en API Gateway ]`

## 6.3. Securitizar con un Authorizer JWT

**Opción recomendada (HTTP API):** API Gateway *HTTP API* soporta **JWT Authorizer** nativo:

1. **Authorization** → **Create authorizer** → tipo **JWT**.
2. *Issuer URL:* `https://<tenant>.b2clogin.com/<tenant-id>/v2.0/`
3. *Audience:* el **Application (client) ID**.
4. Asocia el authorizer a **todas las rutas**.

**Opción REST API:** usa un **Lambda Authorizer** que valide el JWT contra el JWKS de Azure, o deja que el backend Spring Security valide (el gateway solo enruta). Para cumplir "securitizado en el gateway" se recomienda el **JWT Authorizer** de HTTP API.

`[ CAPTURA: Authorizer JWT configurado y asociado a las rutas ]`

## 6.4. Desplegar la API (Stage)

1. **Actions** → **Deploy API** → *New Stage* → nombre `prod`.
2. Copia la **Invoke URL**, ej. `https://abc123.execute-api.us-east-1.amazonaws.com/prod`.

`[ CAPTURA: Stage desplegado con Invoke URL ]`

> En Postman usa esta **Invoke URL** como `{{baseUrl}}` para probar a través del gateway.

---

# 7. Evidencia de pruebas en Postman

Importa la colección `docs/postman/Guias-Despacho.postman_collection.json` y configura las variables:

- `{{baseUrl}}` = Invoke URL del API Gateway (o `http://<EC2-DNS>:8080` para pruebas directas).
- `{{token_gestor}}` = JWT del usuario con rol `Guias.Gestionar`.
- `{{token_descargas}}` = JWT del usuario con rol `Guias.Descargar`.

Pruebas a evidenciar (una captura por cada una):

| # | Petición | Token usado | Resultado esperado |
|---|----------|-------------|--------------------|
| 1 | POST crear guía | Gestor | `201 Created` con el JSON de la guía |
| 2 | POST subir a S3 | Gestor | `200 OK`, estado `SUBIDA_S3` |
| 3 | GET descargar | Descargas | `200 OK`, PDF descargado |
| 4 | PUT modificar | Gestor | `200 OK` con datos actualizados |
| 5 | DELETE eliminar | Gestor | `204 No Content` |
| 6 | GET consultar (transportista+fecha) | Gestor | `200 OK` con la lista |
| 7 | GET descargar con token **Gestor** | Gestor | `403 Forbidden` (no autorizado) |
| 8 | POST crear **sin token** | (ninguno) | `401 Unauthorized` |

`[ CAPTURA: Petición 1 - Crear guía 201 ]`
`[ CAPTURA: Petición 2 - Subir a S3 200 ]`
`[ CAPTURA: Petición 3 - Descargar 200 (PDF) ]`
`[ CAPTURA: Petición 4 - Modificar 200 ]`
`[ CAPTURA: Petición 5 - Eliminar 204 ]`
`[ CAPTURA: Petición 6 - Consultar 200 ]`
`[ CAPTURA: Petición 7 - Descargar con rol Gestor 403 ]`
`[ CAPTURA: Petición 8 - Crear sin token 401 ]`
`[ CAPTURA: Objeto PDF visible dentro del bucket S3 ]`

---

# 8. Conclusiones

- Se implementó un backend Spring Boot con **todos los endpoints securitizados** mediante Spring Security (OAuth2 Resource Server).
- La identidad se gestiona con **Azure AD B2C** y **2 roles** que separan la descarga del resto de operaciones.
- Las guías se generan en PDF y se almacenan en **AWS S3**.
- El backend se empaqueta con **Docker** y se despliega en **EC2**, exponiéndose y securitizándose a través del **AWS API Gateway**.

# 9. Entregables

- [ ] Link al repositorio en GitHub.
- [ ] Este documento (Word) con todas las capturas de evidencia.
- [ ] Colección de Postman con las pruebas.
- [ ] Compartir el link del repositorio en el AVA junto al archivo comprimido (.zip/.rar).
