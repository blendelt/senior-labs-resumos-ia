package com.seniorlabs.resumos.resumo;

import com.seniorlabs.resumos.resumo.ResumoDtos.Direcao;
import com.seniorlabs.resumos.resumo.ResumoDtos.FiltroBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.Ordenacao;
import com.seniorlabs.resumos.resumo.ResumoDtos.PaginaBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoItemBusca;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Busca full-text de resumos usando os recursos nativos do PostgreSQL (tsvector + índice GIN),
 * sem precisar de um motor de busca externo. SQL dinâmico montado só com trechos fixos:
 * todo valor vindo do usuário entra como parâmetro nomeado (sem risco de SQL injection).
 */
@Repository
public class ResumoBuscaRepository {

    static final String CONFIG_FTS = "'pt_br_unaccent'";

    private final NamedParameterJdbcTemplate jdbc;

    public ResumoBuscaRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PaginaBusca buscar(FiltroBusca filtro) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        boolean temTexto = filtro.texto() != null && !filtro.texto().isBlank();

        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (temTexto) {
            where.append(" AND r.busca @@ websearch_to_tsquery(" + CONFIG_FTS + ", :texto)");
            params.addValue("texto", filtro.texto().trim());
        }
        if (filtro.disciplinaId() != null) {
            where.append(" AND d.id = :disciplinaId");
            params.addValue("disciplinaId", filtro.disciplinaId());
        }
        if (filtro.aulaId() != null) {
            where.append(" AND a.id = :aulaId");
            params.addValue("aulaId", filtro.aulaId());
        }
        if (filtro.tags() != null && !filtro.tags().isEmpty()) {
            // o resumo precisa conter TODAS as tags selecionadas
            where.append(" AND (SELECT count(DISTINCT t.tag) FROM resumo_tag t"
                    + " WHERE t.resumo_id = r.id AND t.tag IN (:tags)) = :qtdTags");
            params.addValue("tags", filtro.tags());
            params.addValue("qtdTags", filtro.tags().size());
        }

        String from = " FROM resumo r"
                + " JOIN aula a ON a.id = r.aula_id"
                + " JOIN disciplina d ON d.id = a.disciplina_id";

        Long total = jdbc.queryForObject("SELECT count(*)" + from + where, params, Long.class);
        if (total == null || total == 0) {
            return new PaginaBusca(List.of(), 0, filtro.pagina(), filtro.tamanhoPagina());
        }

        String relevancia = temTexto
                ? "ts_rank(r.busca, websearch_to_tsquery(" + CONFIG_FTS + ", :texto))"
                : "0";

        String sql = "SELECT r.id, r.titulo, left(r.conteudo, 240) AS trecho, length(r.conteudo) AS tamanho,"
                + " r.origem, r.atualizado_em, a.id AS aula_id, a.titulo AS aula_titulo,"
                + " d.id AS disciplina_id, d.nome AS disciplina_nome,"
                + " (SELECT array_agg(t.tag) FROM resumo_tag t WHERE t.resumo_id = r.id) AS tags,"
                + " " + relevancia + " AS relevancia"
                + from + where
                + " ORDER BY " + ordenacao(filtro.ordenacao(), filtro.direcao(), temTexto)
                + " LIMIT :limite OFFSET :deslocamento";
        params.addValue("limite", filtro.tamanhoPagina());
        params.addValue("deslocamento", (long) filtro.pagina() * filtro.tamanhoPagina());

        List<ResumoItemBusca> itens = jdbc.query(sql, params, MAPPER);
        return new PaginaBusca(itens, total, filtro.pagina(), filtro.tamanhoPagina());
    }

    /** Monta o ORDER BY a partir de enums (nunca de texto livre do usuário). */
    static String ordenacao(Ordenacao ordenacao, Direcao direcao, boolean temTexto) {
        String dir = direcao == Direcao.ASC ? "ASC" : "DESC";
        Ordenacao efetiva = ordenacao == null ? Ordenacao.RELEVANCIA : ordenacao;
        return switch (efetiva) {
            case RELEVANCIA -> temTexto
                    ? "relevancia " + dir + ", r.atualizado_em DESC, r.id DESC"
                    : "r.atualizado_em DESC, r.id DESC"; // sem texto não há relevância: usa a data
            case DATA -> "r.atualizado_em " + dir + ", r.id " + dir;
            case TAMANHO -> "length(r.conteudo) " + dir + ", r.id " + dir;
        };
    }

    private static final RowMapper<ResumoItemBusca> MAPPER = (rs, i) -> new ResumoItemBusca(
            rs.getLong("id"),
            rs.getString("titulo"),
            rs.getString("trecho"),
            tags(rs),
            OrigemResumo.valueOf(rs.getString("origem")),
            rs.getInt("tamanho"),
            rs.getLong("aula_id"),
            rs.getString("aula_titulo"),
            rs.getLong("disciplina_id"),
            rs.getString("disciplina_nome"),
            rs.getObject("atualizado_em", OffsetDateTime.class).toInstant(),
            rs.getDouble("relevancia"));

    private static List<String> tags(ResultSet rs) throws SQLException {
        Array array = rs.getArray("tags");
        if (array == null) {
            return List.of();
        }
        return TagNormalizer.ordenar(Arrays.asList((String[]) array.getArray()));
    }
}
