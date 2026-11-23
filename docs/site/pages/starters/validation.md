# Validation

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-validation</artifactId>
</dependency>
```

## `@CurrencyCode`

An ISO 4217 currency code the JDK recognises - `GBP`, not `gbp`, `£` or `POUNDS`. The check asks `java.util.Currency`
rather than matching three capital letters, so `ZZZ` fails too.

```java
public record Money(@Positive long amountMinor, @NotNull @CurrencyCode String currency) {
}

@PostMapping("/quotes")
public Quote quote(@Valid @RequestBody Money money, @RequestParam @CurrencyCode String settleIn) {
    ...
}
```

`null` counts as valid, as with every Bean Validation constraint - pair it with `@NotNull` when the value is required.
The default message is `must be an ISO 4217 currency code, such as GBP`.

With [springforge-web](web.md), a failure in the body and a failure in the query string come back in the same
problem-details shape, each named after its field or parameter.
