# validation commons

Shared code for the `eu.pm.validation` validators, such as
[notnull](https://gitlab.com/mt4321138/validation/notnull) and
[notBlank](https://gitlab.com/mt4321138/validation/notblank).

Each validator is its own artifact: add the ones you want to your project. You
don't add this project yourself; the validators depend on it.

## Modules

| module | used | contents |
|---|---|---|
| `validation-api` | at runtime, by generated validators and your code | `ValidatorService`, `ValidatorProvider`, and the registry that combines every validator for a type |
| `validation-processor` | at compile time, bundled into each validator | the shared annotation-processor base, `ConstraintProcessor` |

## Using validators

```java
ServiceLoader
        .load(ValidatorServiceRegistry.class)
        .findFirst()
        .orElseThrow()
        .getValidatorService(Person.class)
        .validate(person);   // errors from every validator on Person's fields
```

## Writing a validator

To be written with the processor base (see `TASKS.md`).

## Build

```
mvn install
```

Needs JDK 25.
