# Sistema de Gestión de Pedidos y Generación de Guías de Despacho

Backend **Cloud Native** securitizado para una empresa transportista. Permite crear, almacenar (en **AWS S3**), descargar, modificar, eliminar y consultar **guías de despacho**. Toda la autenticación/autorización se realiza con **Azure AD B2C** (OAuth2 / JWT) y los endpoints se exponen a través del **API Gateway de AWS**.

> Actividad sumativa - Semana 6: *"Construyendo una solución Cloud Native considerando la gestión de usuario y componentes"*.

---

## Arquitectura

```
  Cliente (Postman / Frontend)
            │  (Bearer JWT emitido por Azure AD B2C)
            ▼
  ┌──────────────────────┐
  │   AWS API Gateway     │  ← Todos los endpoints registrados y securitizados
  └──────────┬───────────┘
             │  (HTTP hacia EC2)
             ▼
  ┌──────────────────────┐        ┌─────────────────────┐
  │  Backend Spring Boot  │  ───▶  │     Azure AD B2C     │ (valida firma/issuer/audiencia del JWT)
  │  (Docker en EC2)      │        └─────────────────────┘
  │  Spring Security      │
  └──────────┬───────────┘
             │  (AWS SDK v2)
             ▼
  ┌──────────────────────┐
  │       AWS S3          │  ← Guías (PDF) almacenadas
  └──────────────────────┘
```

- **Spring Boot 3.3 / Java 17 / Maven**
- **Spring Security** como *OAuth2 Resource Server* validando los JWT de Azure AD B2C.
- **H2** en memoria para los metadatos de las guías (simple y sin infraestructura externa).
- **AWS SDK v2** para subir/descargar los PDF en S3.
- **OpenPDF** para generar el documento PDF de cada guía.
- **Docker / docker-compose** para empaquetar y ejecutar.

---

## Roles (Azure AD B2C)

Se definen **2 App Roles**, tal como pide el caso:

| Rol (valor en Azure)  | Permisos                                                                 |
|-----------------------|--------------------------------------------------------------------------|
| `Guias.Descargar`     | **Solo** el endpoint de **descargar** guías.                             |
| `Guias.Gestionar`     | El **resto** de endpoints: crear, subir a S3, modificar, eliminar y consultar. |

El nombre de cada rol es configurable por variable de entorno (`APP_ROLE_DESCARGAS`, `APP_ROLE_GESTOR`).

---

## Endpoints REST

| # | Método | Ruta                                         | Descripción                              | Rol requerido      |
|---|--------|----------------------------------------------|------------------------------------------|--------------------|
| 1 | POST   | `/api/guias`                                 | Crear guía de despacho                   | `Guias.Gestionar`  |
| 2 | POST   | `/api/guias/{id}/subir`                      | Generar PDF y subir la guía a S3         | `Guias.Gestionar`  |
| 3 | GET    | `/api/guias/{id}/descargar`                  | Descargar guía (PDF) con validación      | `Guias.Descargar`  |
| 4 | PUT    | `/api/guias/{id}`                            | Modificar / actualizar guía              | `Guias.Gestionar`  |
| 5 | DELETE | `/api/guias/{id}`                            | Eliminar guía específica                 | `Guias.Gestionar`  |
| 6 | GET    | `/api/guias?transportista=X&fecha=YYYY-MM-DD`| Consultar guías por transportista y fecha| `Guias.Gestionar`  |

Endpoints públicos (sin token): `/actuator/health` (para health checks de EC2/Docker).

### Ejemplo de body para crear/actualizar (POST/PUT)

```json
{
  "transportista": "Transportes del Sur SpA",
  "origen": "Santiago",
  "destino": "Concepción",
  "descripcionCarga": "10 pallets de repuestos automotrices",
  "fechaDespacho": "2026-06-30"
}
```

---

## Variables de entorno

Copia `.env.example` a `.env` y completa los valores:

| Variable                  | Descripción                                                    |
|---------------------------|----------------------------------------------------------------|
| `AZURE_B2C_ISSUER_URI`    | Emisor (issuer) del token de Azure AD B2C.                     |
| `AZURE_B2C_JWK_SET_URI`   | URL del JWKS (claves públicas) para validar la firma.          |
| `AZURE_B2C_AUDIENCE`      | Application (client) ID de la API registrada en Azure.         |
| `APP_ROLE_DESCARGAS`      | Nombre del rol de descarga (default `Guias.Descargar`).        |
| `APP_ROLE_GESTOR`         | Nombre del rol gestor (default `Guias.Gestionar`).             |
| `AWS_REGION`              | Región de AWS (ej. `us-east-1`).                               |
| `AWS_S3_BUCKET`           | Bucket de S3 donde se almacenan las guías.                     |
| `AWS_ACCESS_KEY_ID`       | Credencial AWS (en AWS Academy es temporal).                   |
| `AWS_SECRET_ACCESS_KEY`   | Credencial AWS.                                                |
| `AWS_SESSION_TOKEN`       | Token de sesión temporal (requerido en AWS Academy).           |

> En una **EC2 con IAM Role**, las credenciales AWS pueden dejarse vacías: el SDK las toma del rol de la instancia.

---

## Cómo ejecutar

### Opción A — Local con Maven

```bash
cp .env.example .env   # completa los valores
# exporta las variables (o usa un plugin) y luego:
./mvnw spring-boot:run
```

### Opción B — Docker (recomendada)

```bash
cp .env.example .env   # completa los valores
docker compose up --build
```

La API queda disponible en `http://localhost:8080`.

### Despliegue en EC2

1. Instala Docker en la instancia EC2 (Amazon Linux 2):
   ```bash
   sudo yum update -y && sudo yum install -y docker && sudo service docker start
   sudo usermod -aG docker ec2-user
   ```
2. Instala el plugin compose y clona el repositorio.
3. Crea el archivo `.env` con las credenciales de AWS Academy y los datos de Azure.
4. `docker compose up --build -d`
5. Abre el puerto **8080** en el *Security Group* de la EC2.
6. **Importante:** una vez funcionando, actualiza en el API Gateway (y en Postman) la URL base de las APIs por la del DNS público de la EC2 (`http://<EC2-Public-DNS>:8080`).

---

## Documentación paso a paso (entregable)

La guía detallada de configuración de **AWS API Gateway**, **Azure AD B2C** y la **evidencia en Postman** está en:

- [`docs/documentacion-configuracion.md`](docs/documentacion-configuracion.md)

La colección de Postman lista para importar:

- [`docs/postman/Guias-Despacho.postman_collection.json`](docs/postman/Guias-Despacho.postman_collection.json)

---

## Estructura del proyecto

```
gestion-guias-despacho/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── .env.example
├── docs/
│   ├── documentacion-configuracion.md
│   └── postman/Guias-Despacho.postman_collection.json
└── src/main/java/com/transportes/guias/
    ├── GuiasApplication.java
    ├── config/        (SecurityConfig, JwtRoleConverter, AwsS3Config)
    ├── controller/    (GuiaController)
    ├── dto/           (GuiaRequest, GuiaResponse)
    ├── exception/     (GlobalExceptionHandler, RecursoNoEncontradoException)
    ├── model/         (Guia, EstadoGuia)
    ├── repository/    (GuiaRepository)
    └── service/       (GuiaService, S3StorageService, PdfGuiaGenerator)
```
