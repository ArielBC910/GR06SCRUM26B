-- Un índice único admite varios NULL. Cada columna calculada tiene valor solo mientras la fila está
-- activa, así que el historial puede repetirse. Ver docs/concurrencia-hu09.md.

-- Un navegador tiene como máximo una sesión ACTIVA.
ALTER TABLE sesion_estudio
    ADD COLUMN navegador_con_sesion_activa CHAR(36)
        GENERATED ALWAYS AS (CASE WHEN estado = 'ACTIVA' THEN identificador_navegador END) VIRTUAL,
    ADD CONSTRAINT uk_sesion_activa_por_navegador UNIQUE (navegador_con_sesion_activa);

-- Una sesión tiene como máximo un bloque EN_CURSO.
ALTER TABLE bloque_concentracion
    ADD COLUMN sesion_con_bloque_en_curso BIGINT
        GENERATED ALWAYS AS (CASE WHEN estado = 'EN_CURSO' THEN sesion_id END) VIRTUAL,
    ADD CONSTRAINT uk_bloque_en_curso_por_sesion UNIQUE (sesion_con_bloque_en_curso);
