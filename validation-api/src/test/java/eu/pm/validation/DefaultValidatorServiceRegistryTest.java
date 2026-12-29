package eu.pm.validation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultValidatorServiceRegistryTest {

    record Person(String name, String email) {}

    record Address(String street) {}

    /** What a validator library's provider would return: one service per type. */
    private static ValidatorProvider provider(ValidatorService<?>... services) {
        return () -> List.of(services);
    }

    private static <T> ValidatorService<T> service(Class<T> type, Function<T, List<String>> check) {
        return new ValidatorService<>() {
            @Override
            public List<String> validate(T object) {
                return check.apply(object);
            }

            @Override
            public Class<T> type() {
                return type;
            }
        };
    }

    // like a notNull library and a notblank library, both with a validator for Person
    private static final ValidatorProvider NOT_NULL = provider(
            service(Person.class, p -> p.name() == null ? List.of("name must not be null") : List.of()),
            service(Address.class, a -> a.street() == null ? List.of("street must not be null") : List.of()));

    private static final ValidatorProvider NOT_BLANK = provider(
            service(Person.class, p -> p.email() == null || p.email().isBlank()
                    ? List.of("email must not be blank") : List.of()));

    @Test
    void combinesValidatorsFromAllProviders() {
        ValidatorServiceRegistry registry = new DefaultValidatorServiceRegistry(List.of(NOT_NULL, NOT_BLANK));

        ValidatorService<Person> person = registry.getValidatorService(Person.class);

        assertEquals(Person.class, person.type());
        assertEquals(List.of("name must not be null", "email must not be blank"),
                person.validate(new Person(null, " ")), "errors of both providers, in provider order");
        assertEquals(List.of("email must not be blank"), person.validate(new Person("Ada", "")));
        assertEquals(List.of(), person.validate(new Person("Ada", "ada@example.org")));
    }

    /** The errors are a report: callers can't change them, whether there are none, some, or no validator at all. */
    @Test
    void resultIsReadOnly() {
        ValidatorServiceRegistry registry = new DefaultValidatorServiceRegistry(List.of(NOT_NULL, NOT_BLANK));
        ValidatorService<Person> person = registry.getValidatorService(Person.class);

        for (List<String> errors : List.of(
                person.validate(new Person("Ada", "ada@example.org")),
                person.validate(new Person(null, "ada@example.org")),
                person.validate(new Person(null, null)),
                registry.getValidatorService(String.class).validate("anything"))) {
            assertThrows(UnsupportedOperationException.class, () -> errors.add("mine"), errors::toString);
        }
    }

    @Test
    void otherTypesAreNotMixedIn() {
        ValidatorServiceRegistry registry = new DefaultValidatorServiceRegistry(List.of(NOT_NULL, NOT_BLANK));

        assertEquals(List.of("street must not be null"),
                registry.getValidatorService(Address.class).validate(new Address(null)));
    }

    @Test
    void singleValidatorIsReturnedAsIs() {
        ValidatorService<Address> address = service(Address.class, a -> List.of());

        assertSame(address, new DefaultValidatorServiceRegistry(List.of(provider(address)))
                .getValidatorService(Address.class));
    }

    @Test
    void typeWithoutValidatorsGetsNoOp() {
        ValidatorService<String> none = new DefaultValidatorServiceRegistry(List.of(NOT_NULL))
                .getValidatorService(String.class);

        assertEquals(String.class, none.type());
        assertEquals(List.of(), none.validate("anything"));
        assertEquals(List.of(), none.validate(null));
    }

    @Test
    void serviceWithoutTypeIsRejected() {
        ValidatorProvider broken = provider(service(null, o -> List.of()));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new DefaultValidatorServiceRegistry(List.of(broken)));
        assertTrue(e.getMessage().contains("returns no type()"), e.getMessage());
    }

    /** The registry and the providers are both found with ServiceLoader, as in a user's application. */
    @Test
    void discoversRegistryAndProvidersOnClassPath() {
        ValidatorServiceRegistry registry = ValidatorServiceRegistry.get();

        assertInstanceOf(DefaultValidatorServiceRegistry.class, registry);
        assertEquals(List.of("address must not be null"),
                registry.getValidatorService(DiscoveredProvider.Shipment.class)
                        .validate(new DiscoveredProvider.Shipment(null)));
        assertEquals(List.of(), registry.getValidatorService(Person.class).validate(new Person(null, null)),
                "test-only providers passed to other registries are not discovered");
    }

    @Test
    void concurrentFirstAccess() throws Exception {
        int threads = 16;
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<List<String>>> calls = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            calls.add(() -> {
                start.await();
                return new DefaultValidatorServiceRegistry()
                        .getValidatorService(DiscoveredProvider.Shipment.class)
                        .validate(new DiscoveredProvider.Shipment(null));
            });
        }

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<List<String>>> results = new ArrayList<>();
            calls.forEach(c -> results.add(pool.submit(c)));
            start.countDown();
            for (Future<List<String>> result : results) {
                assertEquals(List.of("address must not be null"), result.get());
            }
        }
    }
}
