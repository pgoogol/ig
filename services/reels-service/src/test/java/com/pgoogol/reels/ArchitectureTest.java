package com.pgoogol.reels;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackages;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

import com.pgoogol.reels.shared.exception.AppException;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Egzekucja reguł z .claude/rules: granice pakietów, czysta domena i dostawcy
 * zewnętrzni zamknięci w swoich adapterach.
 *
 * <p>{@code allowEmptyShould} jest potrzebne, dopóki pakiety z kolejnych etapów
 * nie mają jeszcze klas. Reguły obowiązują od pierwszej klasy, która się pojawi.</p>
 */
class ArchitectureTest {

    private static final String BASE = "com.pgoogol.reels";
    private static final String DOMAIN = BASE + ".domain..";
    private static final String SHARED = BASE + ".shared..";

    private static JavaClasses classesUnderTest;

    @BeforeAll
    static void importClasses() {

        classesUnderTest = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.pgoogol");
    }

    @Test
    @DisplayName("każda klasa serwisu siedzi pod com.pgoogol.reels")
    void allClasses_liveUnderServiceBasePackage() {

        // given
        ArchRule rule = classes()
            .should().resideInAPackage(BASE + "..")
            .because("pakiet bezpośrednio pod com.pgoogol kolidowałby z innym serwisem");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("domena zależy tylko od siebie i od Javy")
    void domain_dependsOnlyOnItselfAndJava() {

        // given
        ArchRule rule = classes()
            .that().resideInAPackage(DOMAIN)
            .should().onlyDependOnClassesThat().resideInAnyPackage(DOMAIN, "java..")
            .because("logika domenowa nie zna Springa, Jacksona ani SDK dostawców")
            .allowEmptyShould(true);

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("SDK Gemini zna tylko jego adapter")
    void geminiSdk_isUsedOnlyInGeminiAdapter() {

        // when / then
        onlyPackageMayUse("analysis.gemini", "com.google.genai..").check(classesUnderTest);
    }

    @Test
    @DisplayName("zapytania HTTP wysyłają tylko adaptery Telegrama i Instagrama")
    void httpClient_isUsedOnlyInAdapters() {

        // given
        ArchRule rule = noClasses()
            .that().resideOutsideOfPackages(BASE + ".telegram..", BASE + ".ingest.instagram..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.web.client..")
            .because("obie usługi stoją za portami z domeny");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("zewnętrzny proces uruchamia tylko adapter yt-dlp")
    void externalProcess_isStartedOnlyInYtDlpAdapter() {

        // given
        ArchRule rule = noClasses()
            .that().resideOutsideOfPackage(BASE + ".download.ytdlp..")
            .should().dependOnClassesThat().areAssignableTo(ProcessBuilder.class)
            .orShould().dependOnClassesThat().areAssignableTo(Runtime.class)
            .because("yt-dlp i ffprobe stoją za portem VideoDownloader");

        // when / then
        rule.check(classesUnderTest);
    }

    @ParameterizedTest
    @DisplayName("adapter zna tylko domenę")
    @ValueSource(strings = {"download.ytdlp", "analysis.gemini", "ingest.instagram"})
    void adapter_dependsOnlyOnDomain(String adapterPackage) {

        // given
        String adapter = BASE + "." + adapterPackage + "..";
        DescribedPredicate<JavaClass> restOfService = resideInAPackage(BASE + "..")
            .and(resideOutsideOfPackages(adapter, DOMAIN));
        ArchRule rule = noClasses()
            .that().resideInAPackage(adapter)
            .should().dependOnClassesThat(restOfService)
            .because("wymiana dostawcy nie może ruszyć kolejki ani workera");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("kontrolery REST mieszkają wyłącznie w pakiecie api")
    void controllers_liveOnlyInApiPackage() {

        // given
        ArchRule rule = classes()
            .that().haveSimpleNameEndingWith("Controller")
            .should().resideInAPackage(BASE + ".api..")
            .because("kontrolery, DTO i mappery trzymamy w api")
            .allowEmptyShould(true);

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("obsługa błędów stoi osobno od kontrolerów")
    void exceptionHandling_livesInSharedException() {

        // given
        ArchRule rule = classes()
            .that().areAnnotatedWith(RestControllerAdvice.class)
            .or().areAssignableTo(Throwable.class)
            .should().resideInAPackage(BASE + ".shared.exception..")
            .because("wyjątki, ich kody i zamiana na odpowiedź to jeden temat");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("serwis ma jeden własny wyjątek")
    void appException_isTheOnlyCustomException() {

        // given
        ArchRule rule = classes()
            .that().areAssignableTo(Throwable.class)
            .should().haveFullyQualifiedName(AppException.class.getName())
            .because("przypadki rozróżnia errorCode, a wyniki kroków to typy sealed");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("shared nie zna żadnej funkcji serwisu")
    void shared_dependsOnNoFeaturePackage() {

        // given
        DescribedPredicate<JavaClass> outsideShared = resideInAPackage(BASE + "..")
            .and(resideOutsideOfPackage(SHARED));
        ArchRule rule = noClasses()
            .that().resideInAPackage(SHARED)
            .should().dependOnClassesThat(outsideShared)
            .because("z shared korzystają wszyscy, więc zależność w drugą stronę robi pętlę");

        // when / then
        rule.check(classesUnderTest);
    }

    @Test
    @DisplayName("w config są tylko klasy @Configuration i nie ma ich nigdzie indziej")
    void config_containsOnlyConfigurationClasses() {

        // given
        ArchRule onlyConfiguration = classes()
            .that().resideInAPackage(BASE + ".config..").and().areTopLevelClasses()
            .should().beAnnotatedWith(Configuration.class)
            .because("filtry i właściwości mieszkają przy swojej funkcji");
        ArchRule nowhereElse = classes()
            .that().areAnnotatedWith(Configuration.class)
            .should().resideInAPackage(BASE + ".config..")
            .because("łączenie beanów ma jedno miejsce");

        // when / then
        onlyConfiguration.check(classesUnderTest);
        nowhereElse.check(classesUnderTest);
    }

    @Test
    @DisplayName("wstrzykiwanie wyłącznie przez konstruktor")
    void fields_areNotAutowired() {

        // given
        ArchRule rule = noFields()
            .should().beAnnotatedWith("org.springframework.beans.factory.annotation.Autowired")
            .because("reguła stylu: wstrzykiwanie konstruktorem, nigdy @Autowired na polu")
            .allowEmptyShould(true);

        // when / then
        rule.check(classesUnderTest);
    }

    private static ArchRule onlyPackageMayUse(String adapterPackage, String sdkPackage) {

        return noClasses()
            .that().resideOutsideOfPackage(BASE + "." + adapterPackage + "..")
            .should().dependOnClassesThat().resideInAPackage(sdkPackage)
            .because("typy dostawcy nie wychodzą poza pakiet " + adapterPackage);
    }
}
