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
| `validation-processor` | at compile time, bundled (relocated) into each validator's jar | the shared annotation-processor base, `ConstraintProcessor` |

## Using validators

```java
ValidatorServiceRegistry.get()
        .getValidatorService(Person.class)
        .validate(person);   // errors from every validator on Person's fields
```

### On the module path (JPMS)

`validation-api` is the module `eu.pm.validation`; on the class path nothing
changes. In a modular application, `requires eu.pm.validation;` and the
validator jars (automatic modules) on the module path. A named module ignores
`META-INF/services` files, so the validators generated into it must be
declared by hand, e.g. for notnull:

```java
module my.app {
    requires eu.pm.validation;
    requires eu.pm.validation.notnull;   // automatic module (Automatic-Module-Name)
    provides eu.pm.validation.notnull.NotNullValidatorService
            with my.app.PersonNotNullValidator;
}
```

## Writing a validator

[notnull](https://gitlab.com/mt4321138/validation/notnull) is the reference;
below, `xyz` stands for the validator's name. A validator is one jar with
five small classes, in its own package (`eu.pm.validation.xyz`; package
`eu.pm.validation` belongs to `validation-api`):

| class | what |
|---|---|
| `xyz` | the annotation: `@Target(PARAMETER)`, `@Retention(SOURCE)`, with `String message() default "..."` |
| `xyzValidator` | the check: public, no-argument constructor, `List<String> validate(Object value, String name, String message)` |
| `XyzValidatorService<T>` | an empty interface extending `ValidatorService<T>`; the generated validators implement it |
| `XyzProvider` | `implements ValidatorProvider`, returns `ServiceLoader.load(XyzValidatorService.class)`'s services |
| `xyzProcessor` | `extends ConstraintProcessor`, see below |

```java
public class xyzProcessor extends ConstraintProcessor {

    public xyzProcessor() {
        super(xyz.class.getName(),                    // the annotation
              "Xyz",                                  // generates PersonXyzValidator
              XyzValidatorService.class.getName(),    // also names the services file it writes
              xyzValidator.class.getName());          // the check
    }

    @Override                                         // optional: reject or skip a parameter
    protected Problem check(VariableElement parameter) {
        return parameter.asType().getKind().isPrimitive()
                ? Problem.warning("@xyz on " + parameter.asType() + " has no effect")
                : null;
    }
}
```

and two services files in `src/main/resources/META-INF/services/`:

- `javax.annotation.processing.Processor`: `eu.pm.validation.xyz.xyzProcessor`
- `eu.pm.validation.ValidatorProvider`: `eu.pm.validation.xyz.XyzProvider`

`ConstraintProcessor` does the rest: it checks where the annotation is used,
finds how to read each value back (record accessor, getter, field), and
generates `PersonXyzValidator` plus the user's
`META-INF/services/eu.pm.validation.xyz.XyzValidatorService`. Each validator
writes its own services file, so several validators work in one build.

### pom

```xml
<dependencies>
    <!-- runtime: users get it transitively -->
    <dependency>
        <groupId>eu.pm.validation</groupId>
        <artifactId>validation-api</artifactId>
        <version>${validation-commons.version}</version>
    </dependency>
    <!-- compile time: bundled below, and dropped from the installed pom -->
    <dependency>
        <groupId>eu.pm.validation</groupId>
        <artifactId>validation-processor</artifactId>
        <version>${validation-commons.version}</version>
    </dependency>
</dependencies>
```

The build must not run its own processor (`META-INF/services/javax.annotation.processing.Processor`
is in `target/classes` before the processor is compiled):

```xml
<plugin>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <proc>none</proc>
    </configuration>
</plugin>
```

Bundle `validation-processor` and its template engine (ST4, antlr-runtime)
into the validator's jar with maven-shade-plugin, relocated under the
validator's package. Then:

- users add **one** `annotationProcessorPaths` entry, the validator itself;
- the installed pom no longer lists ST4 or `validation-processor`, so they don't
  reach users' class path as dependencies (the relocated copies inside the jar
  are never loaded at runtime);
- two validators built on different commons versions can't clash, each has its
  own copy under its own package.

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-shade-plugin</artifactId>
    <version>3.6.0</version>
    <dependencies>
        <!-- 3.6.0 ships ASM 9.7, which can't read Java 25 class files -->
        <dependency>
            <groupId>org.ow2.asm</groupId>
            <artifactId>asm</artifactId>
            <version>9.8</version>
        </dependency>
        <dependency>
            <groupId>org.ow2.asm</groupId>
            <artifactId>asm-commons</artifactId>
            <version>9.8</version>
        </dependency>
    </dependencies>
    <executions>
        <execution>
            <phase>package</phase>
            <goals>
                <goal>shade</goal>
            </goals>
            <configuration>
                <artifactSet>
                    <includes>
                        <include>eu.pm.validation:validation-processor</include>
                        <include>org.antlr:ST4</include>
                        <include>org.antlr:antlr-runtime</include>
                    </includes>
                </artifactSet>
                <relocations>
                    <relocation>
                        <pattern>eu.pm.validation.processor</pattern>
                        <shadedPattern>eu.pm.validation.xyz.shaded.processor</shadedPattern>
                    </relocation>
                    <relocation>
                        <pattern>org.stringtemplate</pattern>
                        <shadedPattern>eu.pm.validation.xyz.shaded.org.stringtemplate</shadedPattern>
                    </relocation>
                    <relocation>
                        <pattern>org.antlr</pattern>
                        <shadedPattern>eu.pm.validation.xyz.shaded.org.antlr</shadedPattern>
                    </relocation>
                </relocations>
                <filters>
                    <!-- the bundled jars' metadata; the validator's own stays -->
                    <filter>
                        <artifact>org.antlr:*</artifact>
                        <excludes>
                            <exclude>META-INF/MANIFEST.MF</exclude>
                            <exclude>META-INF/maven/**</exclude>
                        </excludes>
                    </filter>
                    <filter>
                        <artifact>eu.pm.validation:validation-processor</artifact>
                        <excludes>
                            <exclude>META-INF/MANIFEST.MF</exclude>
                            <exclude>META-INF/maven/**</exclude>
                        </excludes>
                    </filter>
                </filters>
                <transformers>
                    <transformer implementation="org.apache.maven.plugins.shade.resource.ServicesResourceTransformer"/>
                </transformers>
                <dependencyReducedPomLocation>${project.build.directory}/dependency-reduced-pom.xml</dependencyReducedPomLocation>
            </configuration>
        </execution>
    </executions>
</plugin>
```

Check the jar after `mvn package`:

```
unzip -l target/xyz-*.jar                  # eu/pm/validation/xyz/shaded/... , no org/ or eu/pm/validation/processor/
unzip -p target/xyz-*.jar META-INF/services/javax.annotation.processing.Processor
                                           # still eu.pm.validation.xyz.xyzProcessor
```

### Where commons comes from

Releases and snapshots of commons are published to this project's GitLab
package registry. The `mt4321138/validation` group's endpoint serves the
packages of every project in the group (commons and the validators), and the
group is public, so no token is needed to read it. Add it to the validator's
pom, and users of the validator add it the same way:

```xml
<repositories>
    <repository>
        <id>gitlab-validation</id>
        <url>https://gitlab.com/api/v4/groups/121471238/-/packages/maven</url>
    </repository>
</repositories>
```

Release commons before a validator that depends on it: `mvn release:prepare`
refuses `-SNAPSHOT` dependencies.

### What users add

```xml
<dependency>
    <groupId>eu.pm.validation</groupId>
    <artifactId>xyz</artifactId>
    <version>...</version>
</dependency>
```

```xml
<plugin>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <annotationProcessorPaths>
            <path>
                <groupId>eu.pm.validation</groupId>
                <artifactId>xyz</artifactId>
                <version>...</version>
            </path>
            <!-- one entry per validator used -->
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

Since JDK 23 javac doesn't run processors found on the class path, so the
`annotationProcessorPaths` entry is required (without Maven:
`javac --processor-path xyz.jar:validation-api.jar`).

## Build

```
mvn install
```

Needs JDK 25.

## Release

As in notnull (`.gitlab-ci.yml`): semantic-release works out the next version
from conventional commits on `main`; the manual `mvn-release` job releases it
(parent and both modules get the same version, tag = version), the tag
pipeline deploys the jars to the package registry and creates the GitLab
release. CI variables needed: `GITLAB_TOKEN`, `GIT_USER_NAME`, `GIT_PASSWORD`.
