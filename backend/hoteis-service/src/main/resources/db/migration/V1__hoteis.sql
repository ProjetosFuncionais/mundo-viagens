CREATE TABLE hoteis (
    id UUID PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    cidade VARCHAR(120) NOT NULL,
    preco_diaria NUMERIC(12,2) NOT NULL CHECK (preco_diaria > 0),
    quartos_totais INTEGER NOT NULL CHECK (quartos_totais > 0)
);
-- Quartos ocupados por reservas; reserva_id referencia uma reserva do serviço de reservas.
CREATE TABLE ocupacoes (
    reserva_id UUID PRIMARY KEY,
    hotel_id UUID NOT NULL REFERENCES hoteis(id),
    chegada TIMESTAMP WITH TIME ZONE NOT NULL,
    cancelada BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_ocupacoes_hotel_chegada ON ocupacoes(hotel_id, chegada, cancelada);
