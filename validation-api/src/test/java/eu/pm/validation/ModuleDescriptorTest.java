package eu.pm.validation;

import org.junit.jupiter.api.Test;

import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The tests run on the class path, where module-info is ignored; this one loads
 * the compiled validation-api as a real module, in its own layer, as a modular
 * application would.
 */
class ModuleDescriptorTest {

    private static final String MODULE = "eu.pm.validation";

    @Test
    void descriptor() throws Exception {
        ModuleDescriptor descriptor = finder().find(MODULE).orElseThrow().descriptor();

        assertEquals(Set.of(MODULE), descriptor.exports().stream().map(ModuleDescriptor.Exports::source)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of(ValidatorProvider.class.getName(), ValidatorServiceRegistry.class.getName()),
                descriptor.uses());
        assertEquals(Set.of("java.base"), descriptor.requires().stream().map(ModuleDescriptor.Requires::name)
                .collect(java.util.stream.Collectors.toSet()), "no dependencies");
    }

    /** On the module path the registry is found through {@code provides}, not the services file. */
    @Test
    void registryIsProvidedOnModulePath() throws Exception {
        ModuleLayer boot = ModuleLayer.boot();
        Configuration configuration = boot.configuration()
                .resolveAndBind(finder(), ModuleFinder.of(), Set.of(MODULE));
        ModuleLayer layer = boot.defineModulesWithOneLoader(configuration, ClassLoader.getPlatformClassLoader());

        // the layer's own copy of the interface, not the class path one this test sees
        Class<?> registryType = layer.findLoader(MODULE).loadClass(ValidatorServiceRegistry.class.getName());

        List<String> found = ServiceLoader.load(layer, registryType).stream()
                .map(provider -> provider.type().getName())
                .toList();
        assertEquals(List.of(DefaultValidatorServiceRegistry.class.getName()), found);
        assertEquals(MODULE, registryType.getModule().getName());
    }

    /** target/classes, where the module was compiled. */
    private static ModuleFinder finder() throws URISyntaxException {
        Path classes = Path.of(ValidatorService.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return ModuleFinder.of(classes);
    }
}
