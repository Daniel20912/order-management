CREATE TABLE device_token
(
    id     BIGSERIAL PRIMARY KEY,
    token  VARCHAR(500) NOT NULL,
    atualizado_em TIMESTAMP NOT NULL
);