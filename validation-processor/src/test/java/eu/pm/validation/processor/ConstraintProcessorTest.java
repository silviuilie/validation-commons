package eu.pm.validation.processor;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import eu.pm.validation.ValidatorService;
import eu.pm.validation.processor.fixture.CheckedProcessor;
import eu.pm.validation.processor.fixture.CheckedValidatorService;
import eu.pm.validation.processor.fixture.FilledProcessor;
import eu.pm.validation.processor.fixture.FilledValidatorService;
import eu.pm.validation.processor.fixture.LimitedProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.annotation.processing.Processor;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs {@link ConstraintProcessor}, through the test constraints {@code @Checked}
 * (null check, like notNull) and {@code @Filled} (blank check, like notBlank), on
 * in-memory sources, and checks the generated validators, the services files and,
 * by loading the compiled classes, what the validators report.
 * Ported from notNull's NotNullProcessorTest (commit 2de0f88).
 */
class ConstraintProcessorTest {

    private static final String CHECKED_SERVICES = "META-INF/services/" + CheckedValidatorService.class.getName();
    private static final String FILLED_SERVICES = "META-INF/services/" + FilledValidatorService.class.getName();

    private static final JavaFileObject PERSON = JavaFileObjects.forSourceString("demo.Person", """
            package demo;

            import eu.pm.validation.processor.fixture.Checked;

            public record Person(@Checked String firstName, String lastName, @Checked String address) {}
            """);

    @Test
    void recordGeneratesValidatorAndServiceFile() throws IOException {
        Compilation compilation = compile(PERSON);

        assertThat(compilation).succeeded();
        assertThat(compilation).generatedSourceFile("demo.PersonCheckedValidator");
        assertEquals(List.of("demo.PersonCheckedValidator"), serviceFileLines(compilation, CHECKED_SERVICES));
    }

    @Test
    void validatorImplementsServiceInterfaceAndType() throws Exception {
        Compilation compilation = compile(PERSON);
        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);

        ValidatorService<Object> validator = validator(classes, "demo.PersonCheckedValidator");

        assertInstanceOf(CheckedValidatorService.class, validator);
        assertEquals(classes.loadClass("demo.Person"), validator.type());
    }

    @Test
    void validateReportsOnlyAnnotatedInvalidFields() throws Exception {
        Compilation compilation = compile(PERSON);
        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);

        ValidatorService<Object> validator = validator(classes, "demo.PersonCheckedValidator");

        assertEquals(List.of("firstName must not be null", "address must not be null"),
                validator.validate(newRecord(classes, "demo.Person", null, null, null)),
                "both annotated fields are null; lastName is not annotated");
        assertEquals(List.of("firstName must not be null"),
                validator.validate(newRecord(classes, "demo.Person", null, null, "street")));
        assertEquals(List.of(),
                validator.validate(newRecord(classes, "demo.Person", "Ada", null, "street")));
    }

    /** The errors are a report: callers can't change them, with or without errors. */
    @Test
    void resultIsReadOnly() throws Exception {
        Compilation compilation = compile(PERSON);
        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);
        ValidatorService<Object> validator = validator(classes, "demo.PersonCheckedValidator");

        for (Object person : List.of(
                newRecord(classes, "demo.Person", "Ada", null, "street"),
                newRecord(classes, "demo.Person", null, null, "street"),
                newRecord(classes, "demo.Person", null, null, null))) {
            List<String> errors = validator.validate(person);
            assertThrows(UnsupportedOperationException.class, () -> errors.add("mine"), errors::toString);
        }
    }

    /** Two classes with the same simple name must not share their field lists. */
    @Test
    void sameSimpleNameInTwoPackages() throws Exception {
        Compilation compilation = compile(
                JavaFileObjects.forSourceString("a.Person", """
                        package a;
                        import eu.pm.validation.processor.fixture.Checked;
                        public record Person(@Checked String name) {}
                        """),
                JavaFileObjects.forSourceString("b.Person", """
                        package b;
                        import eu.pm.validation.processor.fixture.Checked;
                        public record Person(@Checked String email) {}
                        """));

        assertThat(compilation).succeeded();
        assertEquals(Set.of("a.PersonCheckedValidator", "b.PersonCheckedValidator"),
                new HashSet<>(serviceFileLines(compilation, CHECKED_SERVICES)));

        String a = generatedSource(compilation, "a.PersonCheckedValidator");
        String b = generatedSource(compilation, "b.PersonCheckedValidator");
        assertTrue(a.contains("object.name()") && !a.contains("email"), a);
        assertTrue(b.contains("object.email()") && !b.contains("name()"), b);

        ClassLoader classes = classLoader(compilation);
        assertEquals(List.of("name must not be null"),
                validator(classes, "a.PersonCheckedValidator").validate(newRecord(classes, "a.Person", (Object) null)));
        assertEquals(List.of("email must not be null"),
                validator(classes, "b.PersonCheckedValidator").validate(newRecord(classes, "b.Person", (Object) null)));
    }

    /** A write failure in the last round is a compile error, not a processor crash. */
    @Test
    void writeFailureIsReportedAsCompileError() {
        Compilation compilation = compile(
                PERSON,
                // the name the processor wants to generate is already taken
                JavaFileObjects.forSourceString("demo.PersonCheckedValidator", """
                        package demo;
                        public class PersonCheckedValidator {}
                        """));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("CheckedProcessor: FilerException");
    }

    @Test
    void noAnnotationsNoServiceFile() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Plain", """
                package demo;
                public record Plain(String name) {}
                """));

        assertThat(compilation).succeeded();
        assertFalse(compilation.generatedFile(StandardLocation.CLASS_OUTPUT, CHECKED_SERVICES).isPresent());
    }

    /** A nested record gets Outer_InnerCheckedValidator, referring to Outer.Inner. */
    @Test
    void nestedRecord() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Outer", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Outer {
                    public record Inner(@Checked String name) {}
                }
                """));

        assertThat(compilation).succeeded();
        assertEquals(List.of("demo.Outer_InnerCheckedValidator"), serviceFileLines(compilation, CHECKED_SERVICES));

        ClassLoader classes = classLoader(compilation);
        ValidatorService<Object> validator = validator(classes, "demo.Outer_InnerCheckedValidator");
        assertEquals(classes.loadClass("demo.Outer$Inner"), validator.type());
        assertEquals(List.of("name must not be null"),
                validator.validate(newRecord(classes, "demo.Outer$Inner", (Object) null)));
    }

    /** A private (or local) type can't be seen by the generated validator: compile error, not broken code. */
    @Test
    void privateNestedTypeIsCompileError() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Outer", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Outer {
                    private record Hidden(@Checked String name) {}
                }
                """));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("@Checked can't be checked on private type demo.Outer.Hidden");
    }

    /**
     * javac doesn't report annotations inside method bodies to processors, so a
     * local record's annotations are never seen: nothing is generated (and
     * nothing broken). A known limit: local records are not validated.
     */
    @Test
    void localRecordIsIgnored() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Factory", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Factory {
                    Object make() {
                        record Local(@Checked String name) {}
                        return new Local("x");
                    }
                }
                """));

        assertThat(compilation).succeeded();
        assertFalse(compilation.generatedFile(StandardLocation.CLASS_OUTPUT, CHECKED_SERVICES).isPresent());
    }

    /**
     * A plain class is read through a getter, a name() method or a non-private
     * field; a private field without either is a compile error.
     */
    @Test
    void plainClassWithPrivateFields() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Account", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Account {
                    private final String owner;     // read with getOwner()
                    private final String iban;      // read with iban()
                    final String currency;          // package-private: read directly
                    public Account(@Checked String owner, @Checked String iban, @Checked String currency) {
                        this.owner = owner;
                        this.iban = iban;
                        this.currency = currency;
                    }
                    public String getOwner() { return owner; }
                    public String iban() { return iban; }
                }
                """));

        assertThat(compilation).succeeded();
        String source = generatedSource(compilation, "demo.AccountCheckedValidator");
        assertTrue(source.contains("object.getOwner()") && source.contains("object.iban()")
                && source.contains("object.currency,"), source);

        ClassLoader classes = classLoader(compilation);
        Object account = classes.loadClass("demo.Account")
                .getDeclaredConstructor(String.class, String.class, String.class)
                .newInstance(null, "NL00", null);
        assertEquals(List.of("owner must not be null", "currency must not be null"),
                validator(classes, "demo.AccountCheckedValidator").validate(account));

        Compilation unreadable = compile(JavaFileObjects.forSourceString("demo.Secret", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Secret {
                    private final String value;
                    public Secret(@Checked String value) { this.value = value; }
                }
                """));
        assertThat(unreadable).failed();
        assertThat(unreadable).hadErrorContaining("add a non-private getter getValue() or value()");
    }

    /** A method parameter isn't a field of the object; reject it instead of generating broken code. */
    @Test
    void methodParameterIsCompileError() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Service", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public class Service {
                    public void greet(@Checked String name) {}
                }
                """));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("@Checked is supported only on record components and constructor parameters, not on method parameters");
    }

    /** A record in the default package gets a validator without a package line. */
    @Test
    void defaultPackage() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("Point", """
                import eu.pm.validation.processor.fixture.Checked;
                public record Point(@Checked String label) {}
                """));

        assertThat(compilation).succeeded();
        assertEquals(List.of("PointCheckedValidator"), serviceFileLines(compilation, CHECKED_SERVICES));
        assertFalse(generatedSource(compilation, "PointCheckedValidator").contains("package"));

        ClassLoader classes = classLoader(compilation);
        assertEquals(List.of("label must not be null"),
                validator(classes, "PointCheckedValidator").validate(newRecord(classes, "Point", (Object) null)));
    }

    /** message() is used, also when it needs escaping in the generated source. */
    @Test
    void customMessage() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Order", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public record Order(@Checked(message = "is required for \\"shipping\\"") String address,
                                    @Checked String id) {}
                """));

        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);
        assertEquals(List.of("address is required for \"shipping\"", "id must not be null"),
                validator(classes, "demo.OrderCheckedValidator").validate(newRecord(classes, "demo.Order", null, null)));
    }

    /** Errors come in declaration order. */
    @Test
    void errorsInDeclarationOrder() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Letters", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public record Letters(@Checked String zulu, @Checked String alpha, @Checked String mike,
                                      @Checked String bravo, @Checked String yankee) {}
                """));

        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);
        List<String> errors = validator(classes, "demo.LettersCheckedValidator")
                .validate(newRecord(classes, "demo.Letters", null, null, null, null, null));
        assertEquals(List.of("zulu", "alpha", "mike", "bravo", "yankee"),
                errors.stream().map(e -> e.substring(0, e.indexOf(' '))).toList());
    }

    /** The check() hook's warning: the parameter is reported and skipped; only skipped parameters means no validator. */
    @Test
    void primitiveParameter() throws IOException {
        Compilation compilation = compile(
                JavaFileObjects.forSourceString("demo.Item", """
                        package demo;
                        import eu.pm.validation.processor.fixture.Checked;
                        public record Item(@Checked int count, @Checked String name) {}
                        """),
                JavaFileObjects.forSourceString("demo.Counter", """
                        package demo;
                        import eu.pm.validation.processor.fixture.Checked;
                        public record Counter(@Checked long value) {}
                        """));

        assertThat(compilation).succeeded();
        assertThat(compilation).hadWarningContaining("@Checked on int has no effect");
        assertThat(compilation).hadWarningContaining("@Checked on long has no effect");
        String item = generatedSource(compilation, "demo.ItemCheckedValidator");
        assertTrue(item.contains("object.name()") && !item.contains("count"), item);
        assertFalse(compilation.generatedSourceFile("demo.CounterCheckedValidator").isPresent());
        assertEquals(List.of("demo.ItemCheckedValidator"), serviceFileLines(compilation, CHECKED_SERVICES));
    }

    /** The check() hook's error: e.g. a constraint that only supports CharSequence. */
    @Test
    void checkHookErrorFailsCompilation() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Box", """
                package demo;
                import eu.pm.validation.processor.fixture.Filled;
                public record Box(@Filled Integer size) {}
                """));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("@Filled supports only CharSequence (e.g. String), not java.lang.Integer");
    }

    /**
     * The annotation's own values reach the check's constructor, in the order the annotation
     * declares them, whatever order they are written in: defaults, constants, text to escape,
     * enums, classes, arrays (one value without braces too), and every primitive type.
     */
    @Test
    void annotationValuesReachTheCheck() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Limits", """
                package demo;
                import eu.pm.validation.processor.fixture.Limited;
                import java.util.concurrent.TimeUnit;
                public record Limits(
                        @Limited(max = 10) String defaults,
                        @Limited(max = Limits.MAX, min = -1, message = "is wrong", regexp = "\\\\d+\\\"%s\\\\",
                                 unit = TimeUnit.HOURS, type = java.util.Map.Entry.class, names = {"x", "y"},
                                 units = TimeUnit.DAYS, types = {Integer.class, Long.class},
                                 b = -7, s = -300, l = Long.MIN_VALUE, f = 1.5f, d = Double.NaN, c = '\\'', z = false)
                        String all) {
                    static final int MAX = 5 * 4;
                }
                """));

        assertThat(compilation).succeeded();
        ClassLoader classes = classLoader(compilation);
        assertEquals(List.of(
                        "defaults is limited [0, 10, .*, DAYS, java.lang.Object, [], [], [], 1, 2, 3, 4.0, 5.0, c, true]",
                        "all is wrong [-1, 20, \\d+\"%s\\, HOURS, java.util.Map$Entry, [x, y], [DAYS], "
                                + "[java.lang.Integer, java.lang.Long], -7, -300, -9223372036854775808, 1.5, NaN, ', false]"),
                validator(classes, "demo.LimitsLimitedValidator").validate(newRecord(classes, "demo.Limits", null, null)));
    }

    /** One check per set of values, created once with the validator (a pattern is compiled once). */
    @Test
    void fieldsWithTheSameValuesShareACheck() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Shared", """
                package demo;
                import eu.pm.validation.processor.fixture.Limited;
                public record Shared(@Limited(max = 1) String a, @Limited(max = 2) String b,
                                     @Limited(min = 0, max = 1, message = "differs") String c) {}
                """));

        assertThat(compilation).succeeded();
        String source = generatedSource(compilation, "demo.SharedLimitedValidator");
        assertEquals(2, source.split("new eu.pm.validation.processor.fixture.LimitCheck\\(", -1).length - 1, source);

        ClassLoader classes = classLoader(compilation);
        List<String> errors = validator(classes, "demo.SharedLimitedValidator")
                .validate(newRecord(classes, "demo.Shared", null, null, null));
        assertEquals(List.of("a is limited [0, 1", "b is limited [0, 2", "c differs [0, 1"),
                errors.stream().map(e -> e.substring(0, e.indexOf(", .*"))).toList());
    }

    /** The check() hook can read the values, to reject those that make no sense. */
    @Test
    void checkHookSeesTheAnnotationValues() {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.Wrong", """
                package demo;
                import eu.pm.validation.processor.fixture.Limited;
                public record Wrong(@Limited(min = 3, max = 2) String name) {}
                """));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("@Limited min 3 is greater than max 2");
    }

    /**
     * Two validator libraries in one build: each writes its own validators and its
     * own services file (a shared file would fail with "Attempt to reopen a file").
     */
    @Test
    void twoConstraintsInOneBuild() throws Exception {
        Compilation compilation = compile(JavaFileObjects.forSourceString("demo.User", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                import eu.pm.validation.processor.fixture.Filled;
                public record User(@Checked @Filled String name, @Checked Integer age) {}
                """));

        assertThat(compilation).succeeded();
        assertEquals(List.of("demo.UserCheckedValidator"), serviceFileLines(compilation, CHECKED_SERVICES));
        assertEquals(List.of("demo.UserFilledValidator"), serviceFileLines(compilation, FILLED_SERVICES));

        ClassLoader classes = classLoader(compilation);
        Object user = newRecord(classes, "demo.User", " ", null);
        assertEquals(List.of("age must not be null"), validator(classes, "demo.UserCheckedValidator").validate(user));
        assertEquals(List.of("name must not be blank"), validator(classes, "demo.UserFilledValidator").validate(user));
    }

    /**
     * An incremental build merges the services file from the previous build, but
     * drops lines whose validator or validated class is gone. Uses javac with a
     * real output directory, as a build tool would.
     */
    @Test
    void staleServiceEntry(@TempDir Path dir) throws IOException {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path person = source(dir, "demo/Person.java", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public record Person(@Checked String name) {}
                """);
        Path other = source(dir, "demo/Other.java", """
                package demo;
                import eu.pm.validation.processor.fixture.Checked;
                public record Other(@Checked String name) {}
                """);
        Path serviceFile = classes.resolve(CHECKED_SERVICES);

        javacInto(classes, person, other);
        assertEquals(Set.of("demo.PersonCheckedValidator", "demo.OtherCheckedValidator"), lines(serviceFile));

        // only Person recompiled: Other's validator is still valid and stays listed
        javacInto(classes, person);
        assertEquals(Set.of("demo.PersonCheckedValidator", "demo.OtherCheckedValidator"), lines(serviceFile));

        // Other was deleted (its class is gone, its generated validator class is left behind)
        Files.delete(classes.resolve("demo/Other.class"));
        javacInto(classes, person);
        assertEquals(Set.of("demo.PersonCheckedValidator"), lines(serviceFile));

        // and the validator class itself gone as well
        javacInto(classes, person, other);
        Files.delete(classes.resolve("demo/Other.class"));
        Files.delete(classes.resolve("demo/OtherCheckedValidator.class"));
        javacInto(classes, person);
        assertEquals(Set.of("demo.PersonCheckedValidator"), lines(serviceFile));
    }

    // --- helpers ---

    private static Processor[] processors() {
        return new Processor[]{new CheckedProcessor(), new FilledProcessor(), new LimitedProcessor()};
    }

    private static Compilation compile(JavaFileObject... sources) {
        return javac().withProcessors(processors()).compile(sources);
    }

    private static Path source(Path dir, String relative, String code) throws IOException {
        Path file = dir.resolve("src").resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, code);
    }

    /** Compiles {@code sources} with the processors into {@code classes}, which is also on the class path. */
    private static void javacInto(Path classes, Path... sources) throws IOException {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager files = javac.getStandardFileManager(diagnostics, null, null)) {
            Path generated = Files.createDirectories(classes.resolveSibling("generated"));
            JavaCompiler.CompilationTask task = javac.getTask(null, files, diagnostics,
                    List.of("-d", classes.toString(), "-s", generated.toString(),
                            "-classpath", classes + File.pathSeparator + System.getProperty("java.class.path")),
                    null, files.getJavaFileObjects(sources));
            task.setProcessors(List.of(processors()));
            assertTrue(task.call(), diagnostics.getDiagnostics().toString());
        }
    }

    private static Set<String> lines(Path file) throws IOException {
        return Files.readAllLines(file).stream().map(String::trim).filter(l -> !l.isEmpty())
                .collect(Collectors.toSet());
    }

    private static List<String> serviceFileLines(Compilation compilation, String servicesFile) throws IOException {
        JavaFileObject file = compilation.generatedFile(StandardLocation.CLASS_OUTPUT, servicesFile).orElseThrow();
        return file.getCharContent(true).toString().lines().map(String::trim).filter(l -> !l.isEmpty()).toList();
    }

    private static String generatedSource(Compilation compilation, String qualifiedName) throws IOException {
        return compilation.generatedSourceFile(qualifiedName).orElseThrow().getCharContent(true).toString();
    }

    @SuppressWarnings("unchecked")
    private static ValidatorService<Object> validator(ClassLoader classes, String name) throws Exception {
        return (ValidatorService<Object>) classes.loadClass(name).getDeclaredConstructor().newInstance();
    }

    private static Object newRecord(ClassLoader classes, String name, Object... components) throws Exception {
        Class<?> type = classes.loadClass(name);
        Class<?>[] componentTypes = Arrays.stream(type.getRecordComponents())
                .map(RecordComponent::getType)
                .toArray(Class<?>[]::new);
        return type.getDeclaredConstructor(componentTypes).newInstance(components);
    }

    /** Loads the classes the compilation produced; everything else comes from the test class path. */
    private static ClassLoader classLoader(Compilation compilation) {
        Map<String, byte[]> classes = new HashMap<>();
        for (JavaFileObject file : compilation.generatedFiles()) {
            if (file.getKind() != JavaFileObject.Kind.CLASS) {
                continue;
            }
            String path = file.toUri().getPath();
            String binaryName = path
                    .substring(path.indexOf("CLASS_OUTPUT/") + "CLASS_OUTPUT/".length(), path.length() - ".class".length())
                    .replace('/', '.');
            try (InputStream in = file.openInputStream()) {
                classes.put(binaryName, in.readAllBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return new ClassLoader(ConstraintProcessorTest.class.getClassLoader()) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] bytes = classes.get(name);
                if (bytes == null) {
                    throw new ClassNotFoundException(name);
                }
                return defineClass(name, bytes, 0, bytes.length);
            }
        };
    }
}
