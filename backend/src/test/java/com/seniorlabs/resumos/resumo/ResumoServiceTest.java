package com.seniorlabs.resumos.resumo;

import com.seniorlabs.resumos.aula.Aula;
import com.seniorlabs.resumos.aula.AulaService;
import com.seniorlabs.resumos.disciplina.Disciplina;
import com.seniorlabs.resumos.resumo.ResumoDtos.Direcao;
import com.seniorlabs.resumos.resumo.ResumoDtos.FiltroBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.Ordenacao;
import com.seniorlabs.resumos.resumo.ResumoDtos.PaginaBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoRequest;
import com.seniorlabs.resumos.resumo.ResumoService.ResultadoSalvar;
import com.seniorlabs.resumos.shared.error.RecursoNaoEncontradoException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumoServiceTest {

    private final ResumoRepository repository = mock(ResumoRepository.class);
    private final ResumoBuscaRepository buscaRepository = mock(ResumoBuscaRepository.class);
    private final AulaService aulaService = mock(AulaService.class);
    private final ResumoService service = new ResumoService(repository, buscaRepository, aulaService);

    private final Aula aula = new Aula(new Disciplina("Matemática", null), "Funções", 3, null);

    @Test
    void criaResumoNovoComTagsNormalizadasEOrigemManualPorPadrao() {
        when(aulaService.obter(1L)).thenReturn(aula);
        when(repository.findByAulaId(1L)).thenReturn(Optional.empty());
        when(repository.save(any(Resumo.class))).thenAnswer(inv -> inv.getArgument(0));

        ResultadoSalvar resultado = service.salvar(1L,
                new ResumoRequest("  Funções  ", "  Conteúdo  ", List.of("Álgebra", " #funções", "álgebra"), null));

        assertThat(resultado.criado()).isTrue();
        assertThat(resultado.resumo().titulo()).isEqualTo("Funções");
        assertThat(resultado.resumo().conteudo()).isEqualTo("Conteúdo");
        assertThat(resultado.resumo().tags()).containsExactly("álgebra", "funções");
        assertThat(resultado.resumo().origem()).isEqualTo(OrigemResumo.MANUAL);
        assertThat(resultado.resumo().disciplinaNome()).isEqualTo("Matemática");
    }

    @Test
    void substituiOResumoExistenteEmVezDeCriarOutro() {
        Resumo existente = new Resumo(aula, "Antigo", "Texto antigo", OrigemResumo.MANUAL, java.util.Set.of("velha"));
        when(aulaService.obter(1L)).thenReturn(aula);
        when(repository.findByAulaId(1L)).thenReturn(Optional.of(existente));

        ResultadoSalvar resultado = service.salvar(1L,
                new ResumoRequest("Novo", "Texto novo", List.of("nova"), OrigemResumo.IA_TEMA));

        assertThat(resultado.criado()).isFalse();
        assertThat(existente.getTitulo()).isEqualTo("Novo");
        assertThat(existente.getTags()).containsExactly("nova");
        assertThat(existente.getOrigem()).isEqualTo(OrigemResumo.IA_TEMA);
        verify(repository, never()).save(any());
    }

    @Test
    void aulaInexistenteLanca404() {
        when(aulaService.obter(99L)).thenThrow(new RecursoNaoEncontradoException("Aula", 99L));

        assertThatThrownBy(() -> service.salvar(99L, new ResumoRequest("t", "c", null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void buscaSaneiaPaginacaoETags() {
        when(buscaRepository.buscar(any())).thenReturn(new PaginaBusca(List.of(), 0, 0, 100));

        service.buscar(new FiltroBusca("x", null, null, List.of(" Álgebra "), Ordenacao.DATA, Direcao.ASC, -3, 5_000));

        ArgumentCaptor<FiltroBusca> captor = ArgumentCaptor.forClass(FiltroBusca.class);
        verify(buscaRepository).buscar(captor.capture());
        assertThat(captor.getValue().pagina()).isZero();
        assertThat(captor.getValue().tamanhoPagina()).isEqualTo(ResumoService.TAMANHO_PAGINA_MAXIMO);
        assertThat(captor.getValue().tags()).containsExactly("álgebra");
    }
}
