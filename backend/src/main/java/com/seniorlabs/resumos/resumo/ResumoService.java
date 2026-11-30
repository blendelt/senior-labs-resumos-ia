package com.seniorlabs.resumos.resumo;

import com.seniorlabs.resumos.aula.Aula;
import com.seniorlabs.resumos.aula.AulaService;
import com.seniorlabs.resumos.resumo.ResumoDtos.FiltroBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.PaginaBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoRequest;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoResponse;
import com.seniorlabs.resumos.shared.error.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class ResumoService {

    static final int TAMANHO_PAGINA_MAXIMO = 100;

    private final ResumoRepository repository;
    private final ResumoBuscaRepository buscaRepository;
    private final AulaService aulaService;

    public ResumoService(ResumoRepository repository, ResumoBuscaRepository buscaRepository, AulaService aulaService) {
        this.repository = repository;
        this.buscaRepository = buscaRepository;
        this.aulaService = aulaService;
    }

    public ResumoResponse buscarPorAula(Long aulaId) {
        aulaService.obter(aulaId);
        return repository.findByAulaId(aulaId)
                .map(ResumoResponse::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Resumo da aula", aulaId));
    }

    /**
     * Cria ou substitui o resumo da aula (a regra é: uma aula tem no máximo um resumo).
     * É o mesmo endpoint usado para salvar resumos escritos à mão e os gerados pela IA.
     */
    @Transactional
    public ResultadoSalvar salvar(Long aulaId, ResumoRequest request) {
        Aula aula = aulaService.obter(aulaId);
        String titulo = request.titulo().trim();
        String conteudo = request.conteudo().strip();
        OrigemResumo origem = request.origem() == null ? OrigemResumo.MANUAL : request.origem();
        Set<String> tags = TagNormalizer.normalizar(request.tags());

        Optional<Resumo> existente = repository.findByAulaId(aulaId);
        if (existente.isPresent()) {
            Resumo resumo = existente.get();
            resumo.atualizar(titulo, conteudo, origem, tags);
            return new ResultadoSalvar(ResumoResponse.de(resumo), false);
        }
        Resumo novo = repository.save(new Resumo(aula, titulo, conteudo, origem, tags));
        return new ResultadoSalvar(ResumoResponse.de(novo), true);
    }

    @Transactional
    public void excluirPorAula(Long aulaId) {
        Resumo resumo = repository.findByAulaId(aulaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Resumo da aula", aulaId));
        repository.delete(resumo);
    }

    public PaginaBusca buscar(FiltroBusca filtro) {
        int pagina = Math.max(filtro.pagina(), 0);
        int tamanho = Math.clamp(filtro.tamanhoPagina(), 1, TAMANHO_PAGINA_MAXIMO);
        List<String> tags = filtro.tags() == null ? List.of() : List.copyOf(TagNormalizer.normalizar(filtro.tags()));
        return buscaRepository.buscar(new FiltroBusca(filtro.texto(), filtro.disciplinaId(), filtro.aulaId(),
                tags, filtro.ordenacao(), filtro.direcao(), pagina, tamanho));
    }

    public List<String> listarTags() {
        return TagNormalizer.ordenar(repository.listarTags());
    }

    public record ResultadoSalvar(ResumoResponse resumo, boolean criado) {
    }
}
