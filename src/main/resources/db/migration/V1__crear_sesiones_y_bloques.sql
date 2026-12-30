-- Tablas de HU09 según el diagrama entidad-relación. Todas las fechas están en UTC.
-- TIMESTAMP(6) conserva los microsegundos: sin precisión, MySQL redondea al segundo.

CREATE TABLE sesion_estudio (
    id                        BIGINT       NOT NULL AUTO_INCREMENT,
    identificador_navegador   CHAR(36)     NOT NULL,
    estado                    VARCHAR(20)  NOT NULL,
    fecha_creacion_sesion     TIMESTAMP(6) NOT NULL,
    fecha_finalizacion_sesion TIMESTAMP(6) NULL,
    CONSTRAINT pk_sesion_estudio PRIMARY KEY (id),
    CONSTRAINT ck_sesion_estado CHECK (estado IN ('ACTIVA', 'FINALIZADA')),
    INDEX idx_sesion_navegador_estado (identificador_navegador, estado)
) ENGINE = InnoDB;

CREATE TABLE bloque_concentracion (
    id                        BIGINT       NOT NULL AUTO_INCREMENT,
    sesion_id                 BIGINT       NOT NULL,
    duracion_minutos          INTEGER      NOT NULL,
    fecha_inicio_bloque       TIMESTAMP(6) NOT NULL,
    fecha_finalizacion_bloque TIMESTAMP(6) NULL,
    estado                    VARCHAR(20)  NOT NULL,
    CONSTRAINT pk_bloque_concentracion PRIMARY KEY (id),
    CONSTRAINT ck_bloque_estado CHECK (estado IN ('EN_CURSO', 'COMPLETADO')),
    CONSTRAINT ck_bloque_duracion CHECK (duracion_minutos > 0),
    -- T09.4: la fecha de finalización es nula mientras está EN_CURSO y se registra al completarlo.
    CONSTRAINT ck_bloque_finalizacion CHECK ((estado = 'COMPLETADO') = (fecha_finalizacion_bloque IS NOT NULL)),
    -- Sirve a la clave foránea y a la búsqueda del último bloque completado.
    INDEX idx_bloque_sesion_estado_fin (sesion_id, estado, fecha_finalizacion_bloque),
    CONSTRAINT fk_bloque_sesion FOREIGN KEY (sesion_id) REFERENCES sesion_estudio (id)
) ENGINE = InnoDB;
