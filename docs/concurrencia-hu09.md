# Persistencia y concurrencia de HU09

Estado: **implementado con MySQL y Flyway**. La garantía está en la base de datos, no solo en Java.

## Qué se garantiza

1. Un navegador tiene como máximo una sesión `ACTIVA`.
2. Una sesión tiene como máximo un bloque `EN_CURSO`.
3. Por lo tanto, un navegador tiene como máximo un bloque `EN_CURSO` (RN04).
4. Lo anterior se cumple con solicitudes simultáneas a varias instancias, incluso si el navegador todavía no tiene ninguna sesión.
5. Las sesiones `FINALIZADA` y los bloques `COMPLETADO` se conservan y no impiden crear registros nuevos.

La garantía 3 depende de que **una sesión no se finalice mientras tenga un bloque en curso**. HU09 no finaliza sesiones; la historia que lo haga debe respetar esa condición. Además, el servicio busca el bloque en curso por navegador, no solo dentro de la sesión activa.

## Diferencias entre el diseño original y la implementación

Los documentos de [`diseno-hu09`](diseno-hu09/documentacion-t09-4.md) ya incorporan estas diferencias. La tabla conserva el motivo de cada una.

| Diferencia | Implicación | Resolución |
|---|---|---|
| El ERD indicaba `TIMESTAMP` sin precisión. | En MySQL guarda segundos enteros y redondea: un inicio podría quedar hasta medio segundo en el futuro. | Se mantiene el tipo con precisión explícita: `TIMESTAMP(6)`. |
| El ERD pedía un solo bloque `EN_CURSO` por navegador, pero `bloque_concentracion` no guarda el navegador. | No se puede expresar con una sola restricción sin agregar una columna al diseño. | Se combinan dos restricciones: sesión activa por navegador y bloque en curso por sesión. |
| T09.4 pide una sola sesión activa por navegador; el ERD no lo mencionaba. | Sin ella, la regla anterior no queda garantizada. | Se implementa como restricción única. |
| Las restricciones usan dos columnas calculadas que no estaban en el ERD. | Son un detalle de MySQL; no contienen datos nuevos. | No se agregan a las entidades. El ERD ya las muestra. |
| T09.4 pide que la fecha de finalización sea nula solo mientras el bloque está `EN_CURSO`; el ERD no lo indicaba. | Sin una restricción, podría guardarse un bloque completado sin fecha, o uno en curso con ella. | Se implementa como `ck_bloque_finalizacion`. |
| El ERD no incluía índices de consulta. | Sin ellos, MySQL recorrería y bloquearía filas de otros navegadores. | Se agregan `idx_sesion_navegador_estado` e `idx_bloque_sesion_estado_fin`. |
| T09.4 usaba `fechaCreacion`, `fechaInicio` y `fechaFinalizacion`, y no incluía la fecha de finalización de la sesión. | El texto no coincidía con los diagramas finales. | Se usan los nombres de los diagramas, y T09.4 ya está actualizado. |

## Restricciones implementadas

### `V1__crear_sesiones_y_bloques.sql`

- Claves primarias autogeneradas y clave foránea `fk_bloque_sesion`. Una sesión con bloques no se puede borrar directamente en la base.
- `NOT NULL` en todas las columnas, salvo las dos fechas de finalización.
- `ck_sesion_estado` y `ck_bloque_estado`: solo los estados del diseño.
- `ck_bloque_duracion`: duración mayor que cero.
- `ck_bloque_finalizacion`: la fecha de finalización es nula si el bloque está `EN_CURSO` y obligatoria si está `COMPLETADO` (T09.4, sección 6).
- `idx_sesion_navegador_estado`: ubica la sesión de un navegador sin recorrer ni bloquear las de otros.
- `idx_bloque_sesion_estado_fin`: sirve a la clave foránea y a la búsqueda del último bloque completado.

### `V2__garantizar_sesion_activa_y_bloque_en_curso_unicos.sql`

MySQL no tiene índices únicos parciales, pero un índice único admite varios `NULL`. Cada columna calculada tiene valor solo cuando la regla se aplica:

| Columna calculada | Valor | Restricción única |
|---|---|---|
| `sesion_estudio.navegador_con_sesion_activa` | El navegador si la sesión está `ACTIVA`; si no, `NULL` | `uk_sesion_activa_por_navegador` |
| `bloque_concentracion.sesion_con_bloque_en_curso` | La sesión si el bloque está `EN_CURSO`; si no, `NULL` | `uk_bloque_en_curso_por_sesion` |

No se usa `UNIQUE (identificador_navegador)`, porque impediría conservar sesiones históricas. Tampoco `UNIQUE (identificador_navegador, estado)`, porque permitiría una sola sesión `FINALIZADA`.

## Cómo inicia un bloque `ServicioSesion`

1. **Turno en memoria:** ordena las solicitudes del mismo navegador dentro de una instancia. Es una optimización, no una garantía.
2. **Bloqueo de la sesión activa:** si existe, `PESSIMISTIC_WRITE` hace esperar a las demás instancias.
3. **Restricciones únicas:** si no hay sesión, no hay fila que bloquear. Varias instancias pueden intentar crearla, pero MySQL acepta una sola.

La sesión y su bloque se crean en la misma transacción. Si algo falla, no queda ninguno de los dos.

### `flush()` antes de insertar

Al iniciar un bloque cuando el anterior venció, el servicio completa uno e inserta otro en la misma transacción. Hibernate deja pendiente el `UPDATE`, pero ejecuta de inmediato el `INSERT`, porque el `id` lo genera MySQL. Habría dos bloques `EN_CURSO` por un momento y `uk_bloque_en_curso_por_sesion` rechazaría el nuevo.

`repositorioBloque.flush()`, justo después de `bloque.completar(ahora)`, envía primero el estado y la fecha de finalización. No confirma la transacción: si la inserción falla, la actualización también se revierte.

### Aislamiento `READ COMMITTED`

Con el aislamiento predeterminado de MySQL (`REPEATABLE READ`), buscar una sesión que no existe bloquea un rango del índice. Varias instancias obtienen ese bloqueo a la vez y se interbloquean al insertar. En una prueba con 8 instancias simultáneas, 28 de 100 repeticiones agotaron los reintentos.

El servicio usa `READ COMMITTED` en sus transacciones. Así, la solicitud que pierde recibe un error de duplicado, y basta con repetirla una vez.

### Manejo de colisiones

La operación se repite, hasta 3 intentos en total, **solo** cuando:

- MySQL rechaza un duplicado de `uk_sesion_activa_por_navegador` o `uk_bloque_en_curso_por_sesion`; o
- MySQL detecta un interbloqueo (SQLSTATE `40001`).

Cada intento usa una transacción nueva. Al repetir, el servicio encuentra el bloque que creó la otra solicitud y el endpoint responde 409 con él. Cualquier otro error de integridad se propaga sin reintentos, porque indica un defecto.

## Fechas en UTC

El reloj de la aplicación y la conexión usan UTC, y el conector no convierte horas (`preserveInstants=false`). El valor guardado es el mismo sin importar la zona horaria del servidor.

## Pruebas

Resultados del 30 de diciembre de 2026.

### Comprobado

`mvn clean verify` con Flyway 11.20.3 y MySQL real en Testcontainers:

| MySQL | Java 17 | Java 21 |
|---|---|---|
| 8.0 | 93 pasan | 93 pasan |
| 8.4 | 93 pasan | 93 pasan |

De las 93 pruebas, 65 usan MySQL y 28 no necesitan base de datos. Ninguna usa H2.

| Comprobación | Resultado |
|---|---|
| Flyway 11.20.3 en una base nueva, con MySQL 8.0 y 8.4 | Aplica `V1` y `V2` |
| Flyway 11.20.3 en una base ya migrada con 11.7.2, con MySQL 8.0 y 8.4 | No repite migraciones; los datos y el historial quedan iguales |
| Quitar el `flush()`, los reintentos o la migración `V2` en una copia | Las pruebas fallan, así que detectan la ausencia de cada protección |

Las siguientes se ejecutaron antes de actualizar Flyway, con el mismo código del servicio y las mismas migraciones:

| Comprobación | Resultado |
|---|---|
| Inicio sin sesión previa, 8 instancias del servicio a la vez, 150 repeticiones en MySQL 8.4 y 150 en 8.0 | Siempre una sesión y un bloque |
| Dos aplicaciones separadas con el mismo MySQL 8.4, 100 rondas de 10 `POST` simultáneos | En cada ronda, un 201 y nueve 409 con el mismo bloque |
| Registro de consultas de MySQL 8.4 al iniciar después de un bloque vencido | Usa `READ COMMITTED` y envía el `UPDATE` antes del `INSERT` |

`ServicioSesionTest` comprueba las restricciones escribiendo directamente en MySQL, la colisión entre instancias, el historial y la reversión de la transacción. `ControladorSesionTest` comprueba los códigos HTTP y el JSON.

### Todavía requiere pruebas

- El pipeline de Azure con Testcontainers.
- Un servidor MySQL remoto con TLS.
- Carga sostenida con muchos navegadores.
- Un bloque real de 25 minutos, sin adelantar el reloj ni la fecha de inicio.

### Sobre el registro

Cuando MySQL rechaza un duplicado, Hibernate escribe `Duplicate entry` con nivel `ERROR`, aunque el servicio lo resuelva. Solo indica un problema si la solicitud también falla.
