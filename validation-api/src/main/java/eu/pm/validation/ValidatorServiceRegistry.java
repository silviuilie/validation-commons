package eu.pm.validation;

import java.util.ServiceLoader;

/**
 * Finds the validation for a type across all validator libraries on the class
 * path.
 *
 * <pre>{@code
 * List<String> errors = ValidatorServiceRegistry.get()
 *         .getValidatorService(Person.class)
 *         .validate(person);
 * }</pre>
 *
 * @author silviu ilie
 **/
public interface ValidatorServiceRegistry {

    /**
     * @return one service that runs every validator registered for exactly
     * {@code type} and returns all their errors; for a type without validators
     * a service that reports none. Never {@code null}.
     */
    <T> ValidatorService<T> getValidatorService(Class<T> type);

    /**
     * @return the registry listed in
     * {@code META-INF/services/eu.pm.validation.ValidatorServiceRegistry},
     * normally {@link DefaultValidatorServiceRegistry}
     */
    static ValidatorServiceRegistry get() {
        return ServiceLoader.load(ValidatorServiceRegistry.class)
                .findFirst()
                .orElseGet(DefaultValidatorServiceRegistry::new);
    }

}
