CREATE TABLE IF NOT EXISTS usuario_2fa (
    usuario_id        INTEGER      PRIMARY KEY REFERENCES usuarios (id),
    secreto           VARCHAR(64)  NOT NULL,
    activo            BOOLEAN      NOT NULL DEFAULT FALSE,
    ultimo_contador   BIGINT       NOT NULL DEFAULT 0,
    fecha_creacion    TIMESTAMP    NOT NULL DEFAULT NOW(),
    fecha_activacion  TIMESTAMP
);