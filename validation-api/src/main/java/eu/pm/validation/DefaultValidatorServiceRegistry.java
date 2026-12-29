package eu.pm.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * The registry: indexes the services of all {@link ValidatorProvider}s by
 * {@link ValidatorService#type()} and, per type, combines them into one
 * service.
 * <p>
 * The no-argument constructor (used by {@link ServiceLoader}) shares one
 * index, built on first use from the providers found with the context class
 * loader; it never changes afterwards, so the registry is safe to use from
 * several threads.
 *
 * @author silviu ilie
 **/
public class DefaultValidatorServiceRegistry implements ValidatorServiceRegistry {

    /** Loads the providers on first use (lazy holder: thread-safe, once per class loader). */
    private static final class Discovered {
        static final Map<Class<?>, ValidatorService<?>> INDEX =
                index(ServiceLoader.load(ValidatorProvider.class));
    }

    private final Map<Class<?>, ValidatorService<?>> index;

    /** The registry for all providers on the class path. */
    public DefaultValidatorServiceRegistry() {
        this.index = null; // Discovered.INDEX, resolved on first lookup
    }

    /** A registry for exactly these providers, e.g. in tests. */
    public DefaultValidatorServiceRegistry(Iterable<? extends ValidatorProvider> providers) {
        this.index = index(providers);
    }

    @Override
    public <T> ValidatorService<T> getValidatorService(Class<T> type) {
        Map<Class<?>, ValidatorService<?>> services = index != null ? index : Discovered.INDEX;

        @SuppressWarnings("unchecked") // indexed under its own type()
        ValidatorService<T> service = (ValidatorService<T>) services.get(type);

        return service != null ? service : new CompositeValidatorService<>(type, List.of());
    }

    private static Map<Class<?>, ValidatorService<?>> index(Iterable<? extends ValidatorProvider> providers) {
        Map<Class<?>, List<ValidatorService<?>>> byType = new LinkedHashMap<>();
        for (ValidatorProvider provider : providers) {
            for (ValidatorService<?> service : provider.services()) {
                if (service.type() == null) {
                    throw new IllegalStateException(service.getClass().getName()
                            + " (from " + provider.getClass().getName() + ") returns no type()");
                }
                byType.computeIfAbsent(service.type(), k -> new ArrayList<>()).add(service);
            }
        }

        Map<Class<?>, ValidatorService<?>> index = new LinkedHashMap<>();
        byType.forEach((type, services) -> index.put(type, composite(type, services)));
        return Map.copyOf(index);
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // every service in the list has type() == type
    private static ValidatorService<?> composite(Class<?> type, List<ValidatorService<?>> services) {
        return services.size() == 1
                ? services.getFirst()
                : new CompositeValidatorService(type, List.copyOf(services));
    }

    /** Runs several services for the same type and concatenates their errors; none reports nothing. */
    private record CompositeValidatorService<T>(Class<T> type, List<ValidatorService<T>> services)
            implements ValidatorService<T> {

        @Override
        public List<String> validate(T object) {
            List<String> errors = null; // created by the first error
            for (ValidatorService<T> service : services) {
                List<String> found = service.validate(object);
                if (!found.isEmpty()) {
                    if (errors == null) {
                        errors = new ArrayList<>();
                    }
                    errors.addAll(found);
                }
            }
            return errors == null ? List.of() : Collections.unmodifiableList(errors);
        }
    }

}
