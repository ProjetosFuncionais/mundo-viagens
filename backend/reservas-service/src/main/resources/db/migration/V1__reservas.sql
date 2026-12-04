-- user_id, flight_id e hotel_id identificam registros de outros microsserviços (sem chave estrangeira).
CREATE TABLE reservas (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    flight_id VARCHAR(40) NOT NULL,
    hotel_id UUID,
    flight_origem VARCHAR(255) NOT NULL,
    flight_destino VARCHAR(255) NOT NULL,
    flight_partida TIMESTAMP WITH TIME ZONE NOT NULL,
    flight_chegada TIMESTAMP WITH TIME ZONE NOT NULL,
    flight_preco NUMERIC(12,2) NOT NULL,
    flight_assentos INTEGER NOT NULL,
    hotel_nome VARCHAR(255),
    hotel_cidade VARCHAR(255),
    hotel_preco_diaria NUMERIC(12,2),
    payment_method VARCHAR(20) NOT NULL CHECK (payment_method IN ('cartao', 'boleto')),
    status VARCHAR(30) NOT NULL CHECK (status IN ('pendente_pagamento', 'confirmada', 'cancelada')),
    total NUMERIC(12,2) NOT NULL CHECK (total >= 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    multa NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (multa >= 0),
    ticket_id VARCHAR(50)
);
CREATE TABLE cancelamentos (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    reserva_id UUID NOT NULL UNIQUE REFERENCES reservas(id),
    data_cancelamento TIMESTAMP WITH TIME ZONE NOT NULL
);
-- Serializa criação e cancelamento de reservas do mesmo usuário.
CREATE TABLE usuario_locks (user_id UUID PRIMARY KEY);
CREATE INDEX idx_reservas_user_created ON reservas(user_id, created_at);
CREATE INDEX idx_cancelamentos_user_date ON cancelamentos(user_id, data_cancelamento);
