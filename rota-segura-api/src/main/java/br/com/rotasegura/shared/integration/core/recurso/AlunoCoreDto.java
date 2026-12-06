package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * {@code AlunoResource} do CORE. Na lista vem só {@code matricula_vigente}; no detalhe vêm também {@code matriculas}
 * {@code leitores} (envio da biometria a cada leitor) e {@code responsaveis}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AlunoCoreDto(Long id, String nome, String situacao, String cpf, String dataNascimento, String fotoUrl,
                           MatriculaCoreDto matriculaVigente, List<MatriculaCoreDto> matriculas,
                           List<LeitorDoAlunoCoreDto> leitores, List<VinculoResponsavelCoreDto> responsaveis) {

    /** {@code VinculoResponsavelResource}: só vem no detalhe. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record VinculoResponsavelCoreDto(Long responsavelId, String nome) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record LeitorDoAlunoCoreDto(Long leitorId, Boolean enviado) {
    }
}
