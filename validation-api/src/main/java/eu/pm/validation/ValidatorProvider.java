package eu.pm.validation;

import java.util.List;

/**
 * Service provider interface, one implementation per validator library (e.g.
 * notNull's {@code NotNullProvider}), listed in the library's own
 * {@code META-INF/services/eu.pm.validation.ValidatorProvider}.
 * {@link ValidatorServiceRegistry} loads every provider on the class path and
 * combines their services.
 *
 * @author silviu ilie
 **/
public interface ValidatorProvider {

    /**
     * @return all validator services of this library, typically the ones its
     * annotation processor generated in the user's build
     */
    List<ValidatorService<?>> services();

}
