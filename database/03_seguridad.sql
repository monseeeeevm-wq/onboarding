
CREATE TABLE IF NOT EXISTS sesiones (
    id                UUID         PRIMARY KEY,
    usuario_id        INTEGER      NOT NULL REFERENCES usuarios (id),
    dispositivo       VARCHAR(10)  NOT NULL,
    estado            VARCHAR(12)  NOT NULL,
    fecha_creacion    TIMESTAMP    NOT NULL DEFAULT NOW(),
    fecha_expiracion  TIMESTAMP    NOT NULL,
    fecha_cierre      TIMESTAMP,
    CONSTRAINT ck_sesiones_dispositivo CHECK (dispositivo IN ('WEB', 'MOVIL')),
    CONSTRAINT ck_sesiones_estado CHECK (estado IN ('ACTIVA', 'CERRADA', 'EXPIRADA', 'REEMPLAZADA'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_sesiones_una_activa_por_usuario
    ON sesiones (usuario_id) WHERE estado = 'ACTIVA';

CREATE INDEX IF NOT EXISTS idx_sesiones_usuario ON sesiones (usuario_id);