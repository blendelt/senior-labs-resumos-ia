-- Busca sem acento ("funcao" encontra "função") usando o dicionário portuguese + unaccent.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE TEXT SEARCH CONFIGURATION pt_br_unaccent (COPY = portuguese);
ALTER TEXT SEARCH CONFIGURATION pt_br_unaccent
    ALTER MAPPING FOR hword, hword_part, word WITH unaccent, portuguese_stem;

CREATE TABLE disciplina (
    id          BIGSERIAL PRIMARY KEY,
    nome        VARCHAR(120) NOT NULL,
    descricao   VARCHAR(500),
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_disciplina_nome ON disciplina (lower(nome));

CREATE TABLE aula (
    id             BIGSERIAL PRIMARY KEY,
    disciplina_id  BIGINT       NOT NULL REFERENCES disciplina (id) ON DELETE CASCADE,
    titulo         VARCHAR(160) NOT NULL,
    numero         INTEGER,
    data_aula      DATE,
    criado_em      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_aula_disciplina ON aula (disciplina_id);

CREATE TABLE resumo (
    id             BIGSERIAL PRIMARY KEY,
    -- UNIQUE garante no banco a regra "uma aula tem (no máximo) um resumo"
    aula_id        BIGINT       NOT NULL UNIQUE REFERENCES aula (id) ON DELETE CASCADE,
    titulo         VARCHAR(200) NOT NULL,
    conteudo       TEXT         NOT NULL,
    origem         VARCHAR(20)  NOT NULL,
    criado_em      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Coluna gerada para busca full-text: título pesa mais (A) que o conteúdo (B)
    busca          TSVECTOR GENERATED ALWAYS AS (
                       setweight(to_tsvector('pt_br_unaccent'::regconfig, coalesce(titulo, '')), 'A') ||
                       setweight(to_tsvector('pt_br_unaccent'::regconfig, coalesce(conteudo, '')), 'B')
                   ) STORED,
    CONSTRAINT ck_resumo_origem CHECK (origem IN ('MANUAL', 'IA_TEXTO', 'IA_TEMA'))
);
CREATE INDEX idx_resumo_busca ON resumo USING GIN (busca);
CREATE INDEX idx_resumo_atualizado_em ON resumo (atualizado_em);

CREATE TABLE resumo_tag (
    resumo_id  BIGINT      NOT NULL REFERENCES resumo (id) ON DELETE CASCADE,
    tag        VARCHAR(40) NOT NULL,
    PRIMARY KEY (resumo_id, tag)
);
CREATE INDEX idx_resumo_tag_tag ON resumo_tag (tag);
