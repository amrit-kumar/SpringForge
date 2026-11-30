# Testing - containers for the starters

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-testing</artifactId>
    <scope>test</scope>
</dependency>
```

`SpringForgeContainers` is a configuration class holding the infrastructure the starters talk to as Testcontainers,
each marked `@ServiceConnection`: Spring Boot takes a container's address directly, so nothing names a host or a port.
Today that is Kafka, on the same `apache/kafka:4.2.1` image the example's compose file runs.

## In a test

```java
@SpringBootTest
@Import(SpringForgeContainers.class)
class OrderEventsIT {
    ...
}
```

The test gets a real broker without any Kafka configuration, and a `bootstrap-servers` value left in a profile is
overridden rather than obeyed.

## For a local run

Spring Boot can start an application with the same containers, from a launcher on the test classpath:

```java
public class TestExampleApplication {

    public static void main(String[] args) {
        SpringApplication.from(ExampleApplication::main).with(SpringForgeContainers.class).run(args);
    }
}
```

```bash
mvn -pl springforge-example spring-boot:test-run -Dspring-boot.run.profiles=kafka
```

That is how the example runs its Kafka demo without `docker compose`. Docker still has to be running: Testcontainers
starts the containers itself and removes them once the application has stopped.
