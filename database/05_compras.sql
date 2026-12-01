CREATE TABLE IF NOT EXISTS compras (
    id                   BIGSERIAL     PRIMARY KEY,
    usuario_id           INTEGER       NOT NULL REFERENCES usuarios (id),
    llave                VARCHAR(40)   NOT NULL,
    upc                  VARCHAR(15),
    id_servicio          INTEGER       NOT NULL,
    id_producto          INTEGER       NOT NULL,
    servicio             VARCHAR(150)  NOT NULL,
    producto             VARCHAR(250)  NOT NULL,
    referencia           VARCHAR(100),
    monto                NUMERIC(12,2) NOT NULL,
    estado               VARCHAR(14)   NOT NULL,
    codigo_proveedor     VARCHAR(20),
    id_tx                BIGINT,
    autorizacion         VARCHAR(60),
    respuesta_xml        TEXT,
    fecha_creacion       TIMESTAMP     NOT NULL,
    fecha_actualizacion  TIMESTAMP,
    CONSTRAINT ck_compras_estado CHECK (estado IN ('PENDIENTE', 'EXITOSA', 'RECHAZADA', 'POR_CONCILIAR')),
    CONSTRAINT ck_compras_monto CHECK (monto > 0),
    CONSTRAINT uk_compras_usuario_llave UNIQUE (usuario_id, llave),
    CONSTRAINT uk_compras_upc UNIQUE (upc)
);

CREATE INDEX IF NOT EXISTS idx_compras_historial ON compras (usuario_id, estado, fecha_creacion DESC);
