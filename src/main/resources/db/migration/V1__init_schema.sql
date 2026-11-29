CREATE TABLE llm_provider_config
(
    id                   VARCHAR(64)   NOT NULL PRIMARY KEY,
    api_key_ciphertext   VARCHAR(4096) NOT NULL,
    api_key_nonce        VARCHAR(64)   NOT NULL,
    base_url             VARCHAR(512)  NOT NULL,
    builtin              BOOLEAN       NOT NULL,
    created_at           TIMESTAMP(6)  NOT NULL,
    embedding_dimensions INTEGER,
    embedding_model      VARCHAR(128),
    enabled              BOOLEAN       NOT NULL,
    model                VARCHAR(128)  NOT NULL,
    supports_embedding   BOOLEAN       NOT NULL,
    temperature          DOUBLE PRECISION,
    updated_at           TIMESTAMP(6) NOT NULL
);