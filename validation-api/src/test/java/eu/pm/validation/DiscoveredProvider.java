package eu.pm.validation;

import java.util.List;

/** Listed in the test META-INF/services/eu.pm.validation.ValidatorProvider. */
public class DiscoveredProvider implements ValidatorProvider {

    public record Shipment(String address) {}

    @Override
    public List<ValidatorService<?>> services() {
        return List.of(new ValidatorService<Shipment>() {
            @Override
            public List<String> validate(Shipment shipment) {
                return shipment.address() == null ? List.of("address must not be null") : List.of();
            }

            @Override
            public Class<Shipment> type() {
                return Shipment.class;
            }
        });
    }
}
