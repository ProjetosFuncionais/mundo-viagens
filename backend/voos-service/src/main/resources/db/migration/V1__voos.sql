-- Uma linha por rota permite serializar reservas concorrentes entre instâncias do serviço.
CREATE TABLE flight_routes (id VARCHAR(6) PRIMARY KEY);
INSERT INTO flight_routes (id) VALUES ('FL-001'), ('FL-002'), ('FL-003'), ('FL-004');
-- Assentos ocupados por reservas; reserva_id referencia uma reserva do serviço de reservas.
CREATE TABLE assentos_reservados (
    reserva_id UUID PRIMARY KEY,
    flight_id VARCHAR(40) NOT NULL,
    cancelado BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_assentos_flight ON assentos_reservados(flight_id, cancelado);
