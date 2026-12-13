-- Cria do zero um banco de TESTE do Inventy Stamp (versão 1.2.0).
-- Estrutura montada a partir das consultas do aplicativo (pasta dao/); pode diferir em
-- detalhes do banco da loja, mas tem todas as tabelas e colunas que o aplicativo usa.
--
-- Uso (como administrador do MySQL):
--   mysql -u root -p < database/criar-banco-teste.sql
--
-- No Linux o root do MySQL costuma entrar só com "sudo mysql" (sem senha). Nesse caso, crie
-- também um usuário para o aplicativo e use-o no config.properties:
--   CREATE USER 'inventy_teste'@'localhost' IDENTIFIED BY 'teste1234';
--   GRANT ALL PRIVILEGES ON inventy_stamp_teste.* TO 'inventy_teste'@'localhost';

CREATE DATABASE IF NOT EXISTS inventy_stamp_teste CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE inventy_stamp_teste;

CREATE TABLE IF NOT EXISTS usuarios (
    id     INT AUTO_INCREMENT PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL,
    perfil VARCHAR(20)  NOT NULL
);

CREATE TABLE IF NOT EXISTS pedidos (
    id                  INT AUTO_INCREMENT PRIMARY KEY,
    cliente_nome        VARCHAR(150) NOT NULL,
    cliente_telefone    VARCHAR(30),
    anotacao            TEXT,
    tipo_personalizacao VARCHAR(20)  NOT NULL,
    data_confirmacao    DATE         NOT NULL,
    data_entrega        DATE         NOT NULL,
    valor               DECIMAL(10, 2),
    status_pagamento    VARCHAR(20)  NOT NULL,
    situacao            VARCHAR(20)  NOT NULL DEFAULT 'PREPARANDO',
    foto_conclusao      VARCHAR(255),
    resta               DECIMAL(10, 2),
    precisa_nf          BOOLEAN      NOT NULL DEFAULT FALSE,
    dtf_montado         BOOLEAN      NOT NULL DEFAULT FALSE,
    atendente           VARCHAR(50),
    precisa_cupomfiscal BOOLEAN      NOT NULL DEFAULT FALSE, -- "precisa de notinha"
    valor_a_combinar    BOOLEAN      NOT NULL DEFAULT FALSE,
    o_que_falta         TEXT,
    concluido_em        DATETIME,
    no_cesto            BOOLEAN      NOT NULL DEFAULT FALSE,
    criado_em           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demandas_pedido (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    pedido_id    INT          NOT NULL,
    destinatario VARCHAR(20)  NOT NULL,
    texto        TEXT         NOT NULL,
    criado_em    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (pedido_id) REFERENCES pedidos (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS rascunhos_pedido (
    id                   INT AUTO_INCREMENT PRIMARY KEY,
    cliente_nome         VARCHAR(150),
    cliente_telefone     VARCHAR(30),
    anotacao             TEXT,
    tipo_personalizacao  VARCHAR(20),
    data_confirmacao     VARCHAR(10),
    data_entrega         VARCHAR(10),
    valor                VARCHAR(20),
    status_pagamento     VARCHAR(20),
    resta                VARCHAR(20),
    precisa_nf           BOOLEAN   NOT NULL DEFAULT FALSE,
    atendente            VARCHAR(50),
    tamanho_pedido       VARCHAR(50),
    demanda_texto        TEXT,
    demanda_destinatario VARCHAR(20),
    precisa_cupomfiscal  BOOLEAN   NOT NULL DEFAULT FALSE,
    criado_em            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demandas (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    descricao    TEXT        NOT NULL,
    solicitante  VARCHAR(20) NOT NULL,
    destinatario VARCHAR(20) NOT NULL,
    concluida    BOOLEAN     NOT NULL DEFAULT FALSE,
    prazo_data   DATE,
    prazo_hora   VARCHAR(10),
    numero_dia   INT,
    criado_em    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS estatisticas_mes (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    ano              INT            NOT NULL,
    mes              INT            NOT NULL,
    lucro_bruto      DECIMAL(12, 2) NOT NULL DEFAULT 0,
    lucro_bordado    DECIMAL(12, 2) NOT NULL DEFAULT 0,
    lucro_dtf        DECIMAL(12, 2) NOT NULL DEFAULT 0,
    lucro_sublimacao DECIMAL(12, 2) NOT NULL DEFAULT 0,
    lucro_silkscreen DECIMAL(12, 2) NOT NULL DEFAULT 0,
    lucro_brindes    DECIMAL(12, 2) NOT NULL DEFAULT 0,
    UNIQUE KEY uk_ano_mes (ano, mes)
);

CREATE TABLE IF NOT EXISTS gastos (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    estatistica_id INT            NOT NULL,
    categoria      VARCHAR(100)   NOT NULL,
    valor          DECIMAL(12, 2) NOT NULL,
    criado_em      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (estatistica_id) REFERENCES estatisticas_mes (id) ON DELETE CASCADE
);
