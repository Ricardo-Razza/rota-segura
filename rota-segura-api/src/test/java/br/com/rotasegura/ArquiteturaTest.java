package br.com.rotasegura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;

/** Regras de arquitetura do CLAUDE.md (seção 4, regras 4 e 8). */
@AnalyzeClasses(packages = "br.com.rotasegura", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule web_nunca_acessa_integration = noClasses()
            .that().resideInAPackage("br.com.rotasegura..web..")
            .should().dependOnClassesThat().resideInAPackage("br.com.rotasegura..integration..");

    @ArchTest
    static final ArchRule integration_nao_depende_das_camadas_de_cima = noClasses()
            .that().resideInAPackage("br.com.rotasegura..integration..")
            .should().dependOnClassesThat().resideInAnyPackage("br.com.rotasegura..domain..", "br.com.rotasegura..application..", "br.com.rotasegura..web..");

    @ArchTest
    static final ArchRule domain_nao_depende_de_application_nem_web = noClasses()
            .that().resideInAPackage("br.com.rotasegura..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("br.com.rotasegura..application..", "br.com.rotasegura..web..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule application_nao_depende_de_web = noClasses()
            .that().resideInAPackage("br.com.rotasegura..application..")
            .should().dependOnClassesThat().resideInAPackage("br.com.rotasegura..web..")
            .allowEmptyShould(true);

    /** Escrita nas APIs externas é proibida; as exceções são o login do CORE e o repasse dos cadastros (token do usuário; o CORE confere a permissão). */
    @ArchTest
    static final ArchRule somente_get_na_api_externa = noClasses()
            .that().doNotHaveFullyQualifiedName("br.com.rotasegura.shared.integration.core.AuthDoCore")
            .and().doNotHaveFullyQualifiedName("br.com.rotasegura.shared.integration.core.RepasseCore")
            .should().callMethod(RestClient.class, "post")
            .orShould().callMethod(RestClient.class, "put")
            .orShould().callMethod(RestClient.class, "patch")
            .orShould().callMethod(RestClient.class, "delete")
            .orShould().callMethod(RestClient.class, "method", HttpMethod.class);

    /** Adaptador de fonte de dados: classe que implementa uma interface {@code FonteDe...} (PoC ou CORE). */
    private static final DescribedPredicate<JavaClass> ADAPTADOR_DE_FONTE =
            new DescribedPredicate<>("adaptadores de fonte de dados (PoC ou CORE)") {
                @Override
                public boolean test(JavaClass c) {
                    return !c.isInterface() && c.getAllRawInterfaces().stream()
                            .anyMatch(i -> i.getSimpleName().startsWith("FonteDe"));
                }
            };

    /** Serviços só conhecem a interface da fonte; trocar PoC por CORE não mexe neles. */
    @ArchTest
    static final ArchRule application_usa_so_a_interface_da_fonte = noClasses()
            .that().resideInAPackage("br.com.rotasegura..application..")
            .should().dependOnClassesThat(ADAPTADOR_DE_FONTE);

    /** Cada adaptador é escolhido por rota-segura.fonte.<feature>; sem isso, PoC e CORE subiriam juntos. */
    @ArchTest
    static final ArchRule adaptador_de_fonte_escolhido_por_configuracao = classes()
            .that(ADAPTADOR_DE_FONTE)
            .should().beAnnotatedWith(ConditionalOnProperty.class)
            .andShould().resideInAPackage("br.com.rotasegura..integration..");

    @ArchTest
    static final ArchRule dtos_sao_records = classes()
            .that().haveSimpleNameEndingWith("Dto")
            .should().beRecords();
}
