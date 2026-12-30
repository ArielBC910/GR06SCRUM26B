# POMORA

# Documentación del modelo de sesión y bloques

**Tarea T09.4 · Sprint 1 · Diseño del dominio**

**Objetivo:** definir la estructura de las sesiones de estudio y los
bloques de concentración, sus relaciones, estados, restricciones y
reglas de negocio como base para la implementación.

## 1. Alcance

Este diseño corresponde a HU09, relacionada con el inicio y la
recuperación de un bloque individual de concentración. Una sesión
representa una actividad de estudio que puede agrupar varios bloques;
cada bloque representa un período de concentración de 25 minutos.

En Sprint 1 se contempla iniciar, consultar y completar el bloque. La
finalización completa de una sesión y las funcionalidades de pausa o
reanudación se implementarán cuando correspondan a sus historias de
usuario. El estado FINALIZADA se documenta en el modelo, pero su
operación queda fuera del alcance principal de HU09.

## 2. Diagramas

### 2.1 Modelo de dominio

![Modelo de dominio](modelo-dominio.png)

**Figura 1. Modelo de dominio para la gestión de sesiones y bloques de
concentración.**

El diagrama representa las enumeraciones `EstadoSesion` y
`EstadoBloque`, las clases `SesionEstudio` y `BloqueConcentracion`, y
una relación de composición de uno a muchos (1:N). Una sesión contiene
cero o varios bloques; cada bloque pertenece a una única sesión.

### 2.2 Clases de diseño

![Diagrama de clases de diseño](diagrama-clases-diseno.png)

**Figura 2. Clases de HU09 organizadas por paquete.**

### 2.3 Entidad-relación

![Diagrama entidad-relación](diagrama-entidad-relacion.png)

**Figura 3. Tablas `sesion_estudio` y `bloque_concentracion` en MySQL.**

Los tres diagramas se pueden editar en draw.io con el archivo
[`diagramas-pomora.drawio`](diagramas-pomora.drawio).

## 3. Descripción de las clases

### 3.1 SesionEstudio

Representa una sesión completa de estudio asociada a un navegador. Una
sesión puede contener cero o varios bloques de concentración.

| Atributo | Tipo | Descripción |
|---|---|---|
| `id` | `Long` | Identificador único; se genera automáticamente. |
| `identificadorNavegador` | `UUID` | Identificador persistente del navegador obtenido de una cookie. |
| `estado` | `EstadoSesion` | Estado de la sesión: ACTIVA o FINALIZADA. |
| `fechaCreacionSesion` | `LocalDateTime` | Fecha y hora de creación de la sesión. |
| `fechaFinalizacionSesion` | `LocalDateTime` | Fecha y hora de finalización de la sesión; opcional. Permanece nula en HU09, que no finaliza sesiones. |
| `bloques` | `List<BloqueConcentracion>` | Bloques que pertenecen a la sesión. |

### 3.2 BloqueConcentracion

Representa un período individual de concentración perteneciente a una
sesión de estudio. Su duración inicial será de 25 minutos.

| Atributo | Tipo | Descripción |
|---|---|---|
| `id` | `Long` | Identificador único; se genera automáticamente. |
| `duracionMinutos` | `Integer` | Duración del bloque en minutos; inicialmente 25. |
| `fechaInicioBloque` | `LocalDateTime` | Fecha y hora en que comienza el bloque. |
| `fechaFinalizacionBloque` | `LocalDateTime` | Fecha y hora de finalización; nula mientras esté en curso. |
| `estado` | `EstadoBloque` | Estado del bloque: EN_CURSO o COMPLETADO. |
| `sesionEstudio` | `SesionEstudio` | Sesión a la que pertenece el bloque; obligatoria. |

### 3.3 Enumeraciones

-   **EstadoSesion:** ACTIVA, FINALIZADA.
-   **EstadoBloque:** EN_CURSO, COMPLETADO.

## 4. Relación entre entidades

`SesionEstudio` y `BloqueConcentracion` mantienen una relación de
composición de uno a muchos (1:N). La multiplicidad 1 indica que cada
bloque pertenece a una única sesión; 0..\* indica que una sesión puede
contener cero o varios bloques. El rombo negro se ubica en el extremo de
`SesionEstudio`.

## 5. Reglas de negocio

| ID | Regla de negocio |
|---|---|
| RN01 | Una sesión de estudio puede contener varios bloques de concentración. |
| RN02 | Cada bloque de concentración pertenece a una única sesión de estudio. |
| RN03 | Cada bloque tiene una duración inicial de 25 minutos. |
| RN04 | Un navegador no puede tener más de un bloque EN_CURSO al mismo tiempo. |
| RN05 | Un bloque COMPLETADO no puede volver al estado EN_CURSO. |
| RN06 | Al completar un bloque, el sistema registra su fecha de finalización. |
| RN07 | Una sesión FINALIZADA no puede recibir nuevos bloques. |
| RN08 | El navegador se identifica mediante un UUID almacenado en una cookie persistente. |
| RN09 | Si el estudiante no tiene una sesión activa, al iniciar el temporizador se crea una sesión y su primer bloque. |
| RN10 | Si el estudiante tiene una sesión activa, pero no tiene un bloque en curso, se crea otro bloque dentro de esa misma sesión. |

## 6. Restricciones de los atributos

| Atributo | Restricción |
|---|---|
| `SesionEstudio.id` | Obligatorio y autogenerado. |
| `SesionEstudio.identificadorNavegador` | Obligatorio; UUID. Puede repetirse en sesiones históricas. Se impide más de una sesión activa por navegador. |
| `SesionEstudio.estado` | Obligatorio; una sesión nueva inicia en ACTIVA. |
| `SesionEstudio.fechaCreacionSesion` | Obligatorio; se establece al crear la sesión. |
| `SesionEstudio.fechaFinalizacionSesion` | Opcional; permanece nulo durante HU09. |
| `BloqueConcentracion.id` | Obligatorio y autogenerado. |
| `BloqueConcentracion.duracionMinutos` | Obligatorio y mayor que cero; inicialmente 25. |
| `BloqueConcentracion.fechaInicioBloque` | Obligatorio al iniciar el bloque. |
| `BloqueConcentracion.fechaFinalizacionBloque` | Nulo mientras el bloque está EN_CURSO; se registra al completarlo. |
| `BloqueConcentracion.estado` | Obligatorio; un bloque nuevo inicia en EN_CURSO. |
| `BloqueConcentracion.sesionEstudio` | Obligatorio; cada bloque pertenece a una sola sesión. |

## 7. Transiciones de estado

### 7.1 Sesión

ACTIVA → FINALIZADA. Se produce cuando se ejecuta la operación de
finalización de la sesión. Esta operación no forma parte del alcance
principal de HU09.

### 7.2 Bloque

EN_CURSO → COMPLETADO. Se produce cuando el tiempo del bloque llega a
cero. No se permite regresar de COMPLETADO a EN_CURSO. No se incluye
PAUSADO porque la pausa y reanudación corresponden a otra funcionalidad.

## 8. Recuperación del temporizador

Para recuperar el temporizador después de recargar la página o volver a
abrir Pomora, no se depende de un contador mantenido únicamente en el
navegador. Se persisten la fecha de inicio y la duración del bloque;
el tiempo restante se calcula a partir del tiempo transcurrido desde
`fechaInicioBloque`.

**Tiempo restante = duración del bloque − tiempo transcurrido**

Ejemplo: si un bloque de 25 minutos comenzó a las 15:00 y se consulta a
las 15:07, quedan 18 minutos. Si el tiempo transcurrido alcanza la
duración, el bloque debe pasar a COMPLETADO.

El cambio se guarda en la primera consulta o el primer inicio posterior
al vencimiento. La fecha de finalización registrada es la fecha de
inicio más la duración, no la hora de la consulta. El último bloque
COMPLETADO se sigue mostrando hasta que se inicie otro.

## 9. Creación de la sesión y del primer bloque

1.  El estudiante presiona «Iniciar temporizador».
2.  El servidor obtiene el UUID de la cookie persistente; si no existe,
    genera uno y lo guarda en ella.
3.  El servidor busca una sesión ACTIVA asociada a ese identificador.
4.  Si no existe una sesión activa, crea una nueva `SesionEstudio`.
5.  Si el navegador ya tiene un bloque EN_CURSO con tiempo restante, no
    crea otro y devuelve el existente. Si ese bloque ya venció, lo
    completa primero.
6.  Si no hay un bloque EN_CURSO, crea un `BloqueConcentracion` de 25
    minutos.
7.  La creación de la sesión y su primer bloque se realiza dentro de
    una misma transacción para evitar registros incompletos.

## 10. Relación con las tareas del Sprint

| Tarea | Responsabilidad |
|---|---|
| T09.4 – Definición del modelo y reglas | Definir entidades, atributos, relaciones, estados, restricciones y reglas de negocio. |
| T09.5 – Persistencia y servicios | Implementar entidades Java, repositorios y servicios para iniciar, consultar y completar bloques. |

## 11. Consideraciones técnicas

La cookie identifica al navegador durante Sprint 1, pero no sustituye la
autenticación. Se llama `pomora_navegador`, dura un año y se configura
con HttpOnly, SameSite=Lax y Secure cuando se utiliza HTTPS.

La regla de un solo bloque EN_CURSO por navegador se valida en el
servicio y se garantiza en MySQL frente a solicitudes simultáneas, con
dos restricciones únicas: una sesión ACTIVA por navegador y un bloque
EN_CURSO por sesión. La transacción evita una creación parcial de sesión
y bloque. El detalle está en
[Persistencia y concurrencia de HU09](../concurrencia-hu09.md).

Las fechas se guardan en UTC, con precisión de microsegundos.

Los nombres de clases, atributos, enumeraciones y documentación se
mantienen en español, de acuerdo con la convención acordada por el
equipo.
