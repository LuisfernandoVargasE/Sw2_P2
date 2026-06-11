CREATE TABLE IF NOT EXISTS tbl_estado (
    id_estado SERIAL PRIMARY KEY,
    nombre VARCHAR(50) NOT NULL UNIQUE
);

INSERT INTO tbl_estado (nombre) VALUES ('Pendiente') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO tbl_estado (nombre) VALUES ('Pagada') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO tbl_estado (nombre) VALUES ('Vencida') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO tbl_estado (nombre) VALUES ('Anulada') ON CONFLICT (nombre) DO NOTHING;

CREATE TABLE IF NOT EXISTS tbl_factura (
    id_factura SERIAL PRIMARY KEY,
    id_cliente INTEGER NOT NULL,
    fecha_lectura DATE NOT NULL,
    descripcion VARCHAR(500) NOT NULL,
    monto NUMERIC(10, 2) NOT NULL,
    id_estado INTEGER NOT NULL REFERENCES tbl_estado(id_estado)
);

CREATE INDEX IF NOT EXISTS idx_factura_cliente ON tbl_factura(id_cliente);
CREATE INDEX IF NOT EXISTS idx_factura_estado ON tbl_factura(id_estado);
CREATE INDEX IF NOT EXISTS idx_factura_fecha ON tbl_factura(fecha_lectura);

