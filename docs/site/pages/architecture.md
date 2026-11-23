# Architecture rules

Three decisions shape every starter. They are written up as ADRs in the repository's `docs/adr/` directory, and two of
them are checked on every build.

## One starter per concern, none depending on another

A service takes the conventions it wants and nothing else. No starter's pom lists another starter, and no starter's code
uses another starter's classes. Where two starters need the same small thing - the correlation id's header name - it is
duplicated rather than shared.

## Every default backs off

Every bean a starter's auto-configuration declares is `@ConditionalOnMissingBean`, so replacing a default is one bean in
the application. Defaults that are properties are added as the last property source, so any value the application sets
wins.

## Checked by `mvn verify`

`springforge-architecture` runs two ArchUnit rules over the compiled starters as part of the build:

- slices of `com.springforge.(*)..` must not depend on each other;
- every `@Bean` method in an `@AutoConfiguration` class must be `@ConditionalOnMissingBean`.

A violation fails the build and names what is responsible. With a class in the Kafka starter planted to use the
observability starter's filter:

```
FAIL  slices matching 'com.springforge.(*)..' should not depend on each other, because each starter must be usable on its own (ADR-0001)
      Slice kafka depends on Slice observability:
```

The check sees types, not constants: javac copies the value of a `static final String` into the class that uses it, so
reusing another starter's constant leaves no dependency behind to find.

## Tests are deferred

The starters have no automated tests yet (ADR-0002); features are verified by running the example. The architecture
check is a step of the build, not a test.
