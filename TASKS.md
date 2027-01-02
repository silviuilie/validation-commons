# Tasks

> tasks-md v0.1 — format: ~/.claude/skills/tasks/references/spec.md

Shared code for the validator libraries (notnull, notBlank, ...). Each
validator stays its own artifact that users add by hand; this project is a
dependency of every validator, never something users add themselves.
notNull, notBlank and notEmpty are built on it.

Tasks for the whole family live here too: new validators that have no project
yet, and work on several projects (releases, BOM, mirroring). Work on one
existing project goes in that project's TASKS.md.

## Active

- [ ] **T-014 Create the min and max validators** - validators
  - blocked-by: T-010 - needs value from the annotation
  - verify: manual: min and max releases are in the group's package registry and their README examples work
  - notes: Own project and TASKS.md, built on commons like notEmpty; close this one once it is published. Usage: Min 36%, Max 26%. null is valid. TCK values test as in notEmpty (TckValuesTest), from MinMaxConstraintsTest: byte, short, int, long, their wrappers, BigDecimal and BigInteger. To decide: one project or two, and whether double and float are allowed (Jakarta leaves them out because of rounding).
  - added: 2026-12-30 by claude

- [ ] **T-015 Create the pattern validator** - validators
  - blocked-by: T-010 - needs regexp and flags from the annotation
  - verify: manual: a pattern release is in the group's package registry and its README example works
  - notes: Own project and TASKS.md, built on commons like notEmpty; close this one once it is published. Usage: 30%. Compile the regular expression once, not per call; an invalid one should be a compile error. null is valid. TCK values test as in notEmpty (TckValuesTest), from PatternConstraintTest.
  - added: 2026-12-30 by claude

- [ ] **T-016 Create the email validator** - validators
  - verify: manual: an email release is in the group's package registry and its README example works
  - notes: Own project and TASKS.md, built on commons like notEmpty; close this one once it is published. Usage: 24%. Works without T-010 unless it gets options of its own. null is valid. TCK values test as in notEmpty (TckValuesTest), from EmailConstraintTest, which mostly tests a regexp() element, also on StringBuilder. To decide: how strict the check is, and whether to have regexp() (then it needs commons 0.3.0).
  - added: 2026-12-30 by claude

- [ ] **T-017 Mirror the validation projects to GitHub** - mirroring
  - verify: manual: main and the release tags of every validation project appear on GitHub after a push to GitLab
  - notes: One way, GitLab push mirroring, set up by the user: a GitHub organization, one empty repository per project, a fine-grained token (Contents read and write) entered in Settings, Repository, Mirroring repositories. Start with commons. The token expires: note the date.
  - added: 2026-12-30 by claude

## Waiting On

- [ ] **T-007 Integration test: one consumer using notnull and notBlank together** - tests, since 2026-12-27
  - verify: repo: test -d validation-it
  - verify: manual: validation-it builds with both validators on annotationProcessorPaths, a record with @notNull and @notBlank fields compiles, and the registry returns both errors in one list
  - blocked-by: T-006 - needs commons released
  - area: tests
  - added: 2026-12-27 by claude
  - notes: Also waits for both validators to be moved onto commons (notnull
    T-016, notBlank T-020). A non-deployed module validation-it here (or
    the scratchpad consumer made permanent): depends on notnull and
    notblank, both on annotationProcessorPaths, and asserts the combined
    validator. This is the proof for notnull T-017 / notBlank T-019; run it
    in CI against the latest validator releases.

## Someday

- [ ] **T-008 Publish a BOM so users align validator and API versions** - build
  - verify: repo: grep -q 'module.validation-bom./module' pom.xml
  - area: build
  - added: 2026-12-27 by claude
  - notes: validation-bom (packaging pom, dependencyManagement listing
    validation-api, notNull, notBlank, notEmpty at matching versions). Users import
    it once, then add the validators they want without versions. Worth it
    once there are two validators released on commons.

- [ ] **T-018 Reconsider the annotation names: distinct from Jakarta's, not only in case** - naming
  - verify: manual: the user has decided on the names; if they change, each rename has its own task in its project
  - notes: Decided 2027-01-01: keep the Jakarta names in lowercase for now. Why reconsider: @notNull next to @NotNull suggests a Jakarta constraint, but ours has source retention and no groups or payload, so Hibernate Validator and Spring ignore it. Proposal, now -> new: notNull -> required; notBlank -> hasText; notEmpty -> hasContent; size -> hasSize; min -> atLeast; max -> atMost; pattern -> matches; email -> emailAddress. A rename also changes the package, the artifact and the GitLab project, so it gets more expensive with every release.
  - added: 2027-01-01 by claude

## Done

- [x] ~~**T-013 Create the size validator**~~ (2027-01-02) - validators
  - blocked-by: T-010 - needs min and max from the annotation
  - verify: manual: a size release is in the group's package registry and its README example works
  - notes: Own project and TASKS.md, built on commons like notEmpty; close this one once it is published. @size(min, max), min 0 and max unlimited by default; needs commons 0.3.0. Same types as notEmpty (text, collections, maps, arrays), anything else is a compile error. null is valid, as in Jakarta: say so in the README, since notBlank and notEmpty reject it. Compile errors for negative values and min greater than max. Message "size must be between 1 and 10", with {min} and {max} usable in a custom one. TCK values test as in notEmpty (TckValuesTest), from SizeConstraintTest. First of the new validators: Size is in 43% of the repositories that use Bean Validation (counted 2026-12-29).
  - added: 2026-12-30 by claude
  - started: 2027-01-02 by claude
  - confirmed: manual by user 2027-01-02

- [x] ~~**T-010 Pass the annotation's own values (min, max, regexp, ...) to the check**~~ (2026-12-30) - processor
  - verify: repo: grep -rq 'annotationValuesReachTheCheck' validation-processor/src/test/java
  - notes: The annotation's other values (defaults included) go to the constructor of the check, in declaration order; the generated validator has one check per set of values. Validators with only message() generate the same code as with 0.2.0. See "Annotations with values" in the README. Needed before size, min, max and pattern.
  - added: 2026-12-29 by claude
  - started: 2026-12-30 by claude

- [x] ~~**T-011 Return a read-only error list, and allocate none for valid objects**~~ (2026-12-29) - processor
  - verify: repo: grep -rq 'resultIsReadOnly' validation-processor/src/test/java
  - verify: repo: grep -rq 'resultIsReadOnly' validation-api/src/test/java
  - notes: Main goal (user, 2026-12-29): the result is a report, so callers
    shouldn't be able to change it. Make it read-only in every case, with and
    without errors, in the generated validate() and in the registry's
    CompositeValidatorService (also used for types without validators), and
    say so in ValidatorService's javadoc and the README. Second gain: today
    each generated validate() and the composite create an ArrayList even when
    nothing is wrong; return List.of() then. Behaviour change: code that adds
    to the returned list gets UnsupportedOperationException. Baseline in
    ../benchmarks (valid, 3 checks): ours 58 ns / 144 B, Avaje 27 ns / 112 B.
  - added: 2026-12-29 by claude
  - started: 2026-12-29 by claude

- [x] ~~**T-012 Replace StringTemplate so validator jars are a few KB**~~ (2026-12-29) - build
  - verify: repo: ! grep -rqi 'stringtemplate' validation-processor/src
  - verify: repo: ! grep -rq 'org.antlr' pom.xml validation-processor/pom.xml README.md
  - notes: Each validator jar is about 470 KB, nearly all of it StringTemplate
    and antlr-runtime, used for one 25-line template at build time. Use a text
    block and String.formatted instead (decided 2026-12-29, rather than making
    StringTemplate a dependency or publishing the processors separately), so
    users keep one dependency and one annotationProcessorPaths entry. The
    validators get it by upgrading to the commons release that contains this.
  - added: 2026-12-29 by claude
  - started: 2026-12-29 by claude

- [x] ~~**T-009 Add module-info.java to the API (JPMS)**~~ (2026-12-29) - api
  - verify: repo: test -f validation-api/src/main/java/module-info.java
  - area: api
  - added: 2026-12-27 by claude
  - notes: module eu.pm.validation.api exports eu.pm.validation, uses
    ValidatorProvider. Possible only after validators moved out of package
    eu.pm.validation (no split package). The old processor javadoc TODO
    "add module file and exports" lands here.
  - started: 2026-12-29 by claude

- [x] ~~**T-006 Publish the first release (0.1.0)**~~ (2026-12-29) - release
  - verify: manual: eu.pm.validation:validation-api and validation-processor 0.1.0 are in the GitLab package registry and resolve from a clean ~/.m2
  - blocked-by: T-002 - API must be in
  - blocked-by: T-003 - processor base must be in
  - blocked-by: T-005 - needs the release pipeline
  - area: release
  - added: 2026-12-27 by claude
  - notes: Until this exists notnull can build against 0.1.0-SNAPSHOT from
    mvn install. From here on keep validation-api backward compatible
    within a major version: users get one version of it even when two
    validators were built against different ones.
  - confirmed: manual by user 2026-12-29

- [x] ~~**T-005 Add GitLab CI and release setup (as in notnull)**~~ (2026-12-28) - build
  - verify: repo: test -f .gitlab-ci.yml
  - verify: repo: test -f .m2/settings.xml
  - blocked-by: T-001 - needs the project and its GitLab remote
  - area: build
  - added: 2026-12-27 by claude
  - notes: Copy .gitlab-ci.yml and .m2/settings.xml from ../notnull
    (to-be-continuous maven + semantic-release, gitlab-release job), set
    distributionManagement to the GitLab package registry for all modules,
    and CI variables GITLAB_TOKEN, GIT_USER_NAME, GIT_PASSWORD. Validators
    must be able to resolve commons from that registry: document the
    <repositories> entry they need.

- [x] ~~**T-004 Document how a validator bundles validation-processor and ST4 (shade + relocate)**~~ (2026-12-27) - build
  - verify: repo: grep -q 'relocation' README.md
  - verify: repo: grep -q 'annotationProcessorPaths' README.md
  - blocked-by: T-003 - describes the processor module
  - area: build
  - added: 2026-12-27 by claude
  - notes: README section "Writing a validator": depend on validation-api
    (normal compile dependency, users get it transitively) and on
    validation-processor + ST4 bundled into the validator jar with
    maven-shade-plugin, relocated to eu.pm.validation.<validator>.shaded,
    so (a) nothing compile-time lands on users' runtime class path,
    (b) users need a single annotationProcessorPaths entry, (c) two
    validators built against different commons versions can't clash. Give
    the shade config to copy, and the user-side setup (dependency +
    annotationProcessorPaths). Check: the shaded jar's
    META-INF/services/javax.annotation.processing.Processor still names the
    validator's processor.

- [x] ~~**T-003 validation-processor: shared annotation-processor base extracted from notnull**~~ (2026-12-27) - processor
  - verify: repo: test -f validation-processor/src/main/java/eu/pm/validation/processor/ConstraintProcessor.java
  - verify: repo: grep -rq 'nestedRecord' validation-processor/src/test/java
  - verify: repo: grep -rq 'staleServiceEntry' validation-processor/src/test/java
  - verify: repo: ! grep -rq 'new STRawGroupDir(' validation-processor/src/main/java
  - blocked-by: T-001 - needs the module
  - blocked-by: T-002 - the generated code implements the API's interfaces
  - area: processor
  - added: 2026-12-27 by claude
  - notes: Package eu.pm.validation.processor; depends on validation-api and
    ST4. An abstract ConstraintProcessor that a validator subclasses with
    only: its annotation class, its constraint name (NotNull, NotBlank),
    its template resource, its service interface name, and an optional
    per-parameter type check (e.g. notBlank's CharSequence-only). Move from
    notnull's notNullProcessor (as of commit 2de0f88), unchanged in
    behaviour: collect() with the constructor-only rule, primitive
    warning hook, notVisibleReason(), accessor() and accessible(); the
    message() read via getConstantExpression; declaration-order
    LinkedHashMaps; nested and default-package naming; services-file
    writing plus stillValid() stale filtering; error reporting without an
    element in the last round. Changes while moving: generated class name
    gets the constraint, Person -> PersonNotNullValidator,
    Outer.Inner -> Outer_InnerNotNullValidator; each validator writes its
    own services file META-INF/services/<its service interface>, never a
    shared one (removes the FilerException when notnull and notBlank run
    in one build); template loaded with getClass().getResource /
    the subclass's class loader instead of STRawGroupDir (notnull T-013).
    Port notnull's NotNullProcessorTest cases as generic tests using a
    test-only annotation and template.

- [x] ~~**T-002 validation-api: runtime API and the single aggregating registry**~~ (2026-12-27) - api
  - verify: repo: test -f validation-api/src/main/java/eu/pm/validation/ValidatorService.java
  - verify: repo: test -f validation-api/src/main/java/eu/pm/validation/ValidatorProvider.java
  - verify: repo: test -f validation-api/src/main/java/eu/pm/validation/ValidatorServiceRegistry.java
  - verify: repo: grep -q 'type()' validation-api/src/main/java/eu/pm/validation/ValidatorService.java
  - verify: repo: grep -rq 'combinesValidatorsFromAllProviders' validation-api/src/test/java
  - verify: repo: grep -rq 'typeWithoutValidatorsGetsNoOp' validation-api/src/test/java
  - blocked-by: T-001 - needs the module
  - area: api
  - added: 2026-12-27 by claude
  - notes: Package eu.pm.validation, no dependencies at all: this is what
    the generated code needs at runtime and what users get transitively.
    Contents:
    ValidatorService<T> with List<String> validate(T) and Class<T> type()
    (replaces the type-name string matching, notnull T-009) and no
    self-registration (notnull T-008);
    Validator (the per-field check interface, kept from notnull);
    ValidatorProvider SPI: List<ValidatorService<?>> services(), one per
    validator library, listed in that library's own static
    META-INF/services/eu.pm.validation.ValidatorProvider;
    ValidatorServiceRegistry + DefaultValidatorServiceRegistry: loads all
    providers once (lazy holder), indexes by type() in a ConcurrentHashMap,
    and for a type returns one composite ValidatorService that runs every
    library's validator for it and concatenates the errors; a type with
    none gets a validator that reports nothing (notnull T-007). Static
    META-INF/services/eu.pm.validation.ValidatorServiceRegistry here only.
    No registerAll / KNOWN_VALIDATORS (notnull T-018). Tests:
    combinesValidatorsFromAllProviders (two test providers, one type),
    typeWithoutValidatorsGetsNoOp, and concurrent first access.

- [x] ~~**T-001 Scaffold the commons project (multi-module Maven, git, GitLab remote)**~~ (2026-12-27) - build
  - verify: repo: test -f pom.xml
  - verify: repo: grep -q 'packaging.pom./packaging' pom.xml
  - verify: repo: grep -q 'module.validation-api./module' pom.xml
  - verify: repo: grep -q 'module.validation-processor./module' pom.xml
  - verify: repo: test -d .git
  - verify: repo: git remote get-url origin
  - area: build
  - added: 2026-12-27 by claude
  - notes: Parent pom eu.pm.validation:validation-commons (packaging pom,
    version 0.1.0-SNAPSHOT) with modules validation-api and
    validation-processor, released together with one version. Set
    maven.compiler.release 25, UTF-8, pinned maven-compiler-plugin 3.15.0
    and maven-surefire-plugin 3.5.4, junit-jupiter + compile-testing for
    tests (as in notnull). .gitignore: target/, .idea/, *.iml, .DS_Store,
    .m2/repository/. Create the GitLab project (e.g.
    gitlab.com/mt4321138/validation/commons) and set origin; <scm> and
    <url> in the pom pointing there.

## Runners
