/**
 * The runtime part shared by all {@code eu.pm.validation} validators: the
 * service interfaces and the registry that combines every validator for a
 * type.
 * <p>
 * On the class path the module descriptor is ignored and the
 * {@code META-INF/services} files are used, as before. On the module path the
 * registry is found through {@code provides} below, and validator libraries
 * (as named or automatic modules) provide {@link eu.pm.validation.ValidatorProvider}.
 *
 * @author silviu ilie
 */
module eu.pm.validation {
    exports eu.pm.validation;

    uses eu.pm.validation.ValidatorProvider;
    uses eu.pm.validation.ValidatorServiceRegistry;

    provides eu.pm.validation.ValidatorServiceRegistry
            with eu.pm.validation.DefaultValidatorServiceRegistry;
}
