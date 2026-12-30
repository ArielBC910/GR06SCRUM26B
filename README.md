# GR06SCRUM26B
Pomora · Aplicación web para organizar sesiones de estudio y descansos con la técnica Pomodoro.

## Desarrollo local

Requisitos de desarrollo: JDK 17 o superior y Maven 3.6.3 o superior.

```shell
mvn verify
mvn spring-boot:run
```

`mvn verify` compila y empaqueta Pomora, y verifica la conexión a la base de datos a través de JPA con una instancia H2 en memoria. Al iniciar la aplicación, H2 almacena los datos locales en `data/`, que está excluido de Git. El servidor usa el puerto 8080.

Azure Pipelines ejecuta la verificación de Maven en los pull requests dirigidos a `main`.

## Arquitectura MVC

| Parte | Ubicación | Responsabilidad |
|---|---|---|
| Vista | `src/main/resources/templates/` | Plantillas Thymeleaf que muestran los datos del controlador. |
| Controlador | `ec.edu.epn.pomora.controlador` | Atiende peticiones HTTP y elige la vista. `ControladorInicio` atiende `GET /`. |
| Modelo | `ec.edu.epn.pomora.model` | Ubicación prevista para las entidades y los datos del dominio cuando se implementen las sesiones. |

Al incorporar el temporizador, las reglas de negocio irán en `service` y el acceso a datos en `repository`, bajo el mismo paquete base. Los controladores delegarán en servicios.

## Desarrollo con MySQL

Con una cuenta administradora de un servidor MySQL, crea la base de datos y una cuenta dedicada. Este ejemplo es para un servidor en la misma máquina. Sustituye la contraseña de ejemplo antes de ejecutar el SQL.

```sql
CREATE DATABASE IF NOT EXISTS pomora CHARACTER SET utf8mb4;
CREATE USER 'pomora_app'@'localhost' IDENTIFIED BY '<contraseña-propia>';
GRANT SELECT, INSERT, UPDATE, DELETE ON pomora.* TO 'pomora_app'@'localhost';
```

Configura estas variables en tu entorno local y arranca con el perfil MySQL:

| Variable | Valor |
|---|---|
| `POMORA_DB_URL` | Por defecto, `jdbc:mysql://localhost:3306/pomora`. Para un servidor remoto, configura la URL JDBC con la verificación TLS correspondiente. |
| `POMORA_DB_USER` | El usuario dedicado, por ejemplo `pomora_app`. |
| `POMORA_DB_PASSWORD` | La contraseña de esa cuenta. Guárdala fuera de Git. |

```shell
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

Abre `http://localhost:8080/` para comprobar que el servidor inició. JPA valida el esquema al arrancar. Cuando el equipo añada entidades, incorpora las migraciones correspondientes antes de desplegar.
