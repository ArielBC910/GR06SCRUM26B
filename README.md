# GR06SCRUM26B
Pomora · Aplicación web para organizar sesiones de estudio y descansos con la técnica Pomodoro.

## Desarrollo local

Requisitos: JDK 17 o superior, Maven 3.6.3 o superior y MySQL 8.0 u 8.4. Las pruebas necesitan además Docker en marcha.

### 1. Preparar MySQL

Elige una opción y sustituye `<contraseña-propia>`.

**Con Docker:**

```shell
docker run -d --name pomora-mysql -p 127.0.0.1:3306:3306 -v pomora-mysql:/var/lib/mysql -e MYSQL_RANDOM_ROOT_PASSWORD=yes -e MYSQL_DATABASE=pomora -e MYSQL_USER=pomora_app -e "MYSQL_PASSWORD=<contraseña-propia>" mysql:8.4
```

**Con un servidor MySQL instalado**, desde una cuenta administradora:

```sql
CREATE DATABASE IF NOT EXISTS pomora CHARACTER SET utf8mb4;
CREATE USER 'pomora_app'@'localhost' IDENTIFIED BY '<contraseña-propia>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON pomora.* TO 'pomora_app'@'localhost';
```

Los permisos `CREATE`, `ALTER`, `INDEX` y `REFERENCES` los usa Flyway para crear las tablas.

### 2. Definir las variables de entorno

| Variable | Valor |
|---|---|
| `POMORA_DB_USER` | Obligatoria. El usuario dedicado, por ejemplo `pomora_app`. |
| `POMORA_DB_PASSWORD` | Obligatoria. La contraseña de esa cuenta. Guárdala fuera de Git. |
| `POMORA_DB_URL` | Opcional. Por defecto, `jdbc:mysql://localhost:3306/pomora`. Para un servidor remoto, configura la URL JDBC con la verificación TLS correspondiente. |

En PowerShell:

```powershell
$env:POMORA_DB_USER = "pomora_app"
$env:POMORA_DB_PASSWORD = "<contraseña-propia>"
```

En Linux o macOS:

```shell
export POMORA_DB_USER=pomora_app
export POMORA_DB_PASSWORD='<contraseña-propia>'
```

### 3. Ejecutar

```shell
mvn spring-boot:run
```

Al iniciar, Flyway aplica las migraciones pendientes e Hibernate comprueba que el esquema coincida con las entidades. Abre `http://localhost:8080/`.

Si aparece `Access denied for user '${POMORA_DB_USER}'`, las variables no están definidas en esa terminal.

### Migraciones

Están en `src/main/resources/db/migration`. Para cambiar el esquema, agrega un archivo `V<número>__<descripción>.sql`; no edites una migración que ya se haya aplicado. Si la base `pomora` ya contiene tablas que no creó Flyway, la aplicación no arranca y no las modifica.

### Pruebas

```shell
mvn clean verify
```

Las pruebas levantan un MySQL 8.4 desechable con Testcontainers; no usan tu base de datos ni las variables anteriores. Sin Docker, puedes indicar otra base **vacía y exclusiva para pruebas**, porque borran sus datos:

```shell
mvn clean verify "-Dspring.datasource.url=jdbc:mysql://localhost:3306/pomora_pruebas" "-Dspring.datasource.username=<usuario>" "-Dspring.datasource.password=<contraseña>"
```

Azure Pipelines ejecuta la verificación de Maven en los pull requests dirigidos a `main`.

## Arquitectura MVC

| Parte | Ubicación | Responsabilidad |
|---|---|---|
| Vista | `src/main/resources/templates/` | Plantillas Thymeleaf que muestran los datos del controlador. |
| Controlador | `ec.edu.epn.pomora.controlador` | Atiende peticiones HTTP. `ControladorInicio` atiende `GET /` y elige la vista. `ControladorSesion` atiende `GET /api/bloques/actual` y `POST /api/bloques`. |
| Modelo | `ec.edu.epn.pomora.modelo` | Entidades `SesionEstudio` y `BloqueConcentracion`, con sus estados. |
| Servicio | `ec.edu.epn.pomora.servicio` | Reglas de negocio y transacciones, en `ServicioSesion`. |
| Repositorio | `ec.edu.epn.pomora.repositorio` | Acceso a datos con Spring Data JPA. |

Los controladores delegan en los servicios, y estos usan los repositorios.
