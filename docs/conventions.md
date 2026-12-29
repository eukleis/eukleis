# Code conventions

## Where tests go

The test folders mirror the source folders. The tests of `Sha256.kt` in `hashes/src/commonMain/kotlin/dev/eukleis/hashes/` are in `Sha256Test.kt` in `hashes/src/commonTest/kotlin/dev/eukleis/hashes/`. A source file in a folder below that one gets its test file in the folder of the same name.

Until a function of `curves` or `ciphers` has its code, its test is a dummy: it calls the function as a user of the library would and expects the `NotImplementedError`. Many dummy tests have to make an object first, through a constructor or a function that is a stub too. A dummy test fails once its function has its code and everything that the test calls before it has its code too. The tests of what the function does replace it then.

Classes that share their behaviour, such as the numbers and the curves of `curves`, share their tests too: an abstract test class holds them, and each class has a test class that extends it. After you add a test to an abstract class, run the JS tests with `./gradlew --no-build-cache :curves:clean :curves:jsNodeTest`. The usual command leaves the new test out of the test classes that did not change, and reports no error. `clean` alone does not help after that, because Gradle then takes the incomplete output from its build cache.

[Test vectors](test-vectors.md) says how a test reads a published vector file.

## Which exceptions a function declares

A public function or constructor that needs no opt-in carries `@Throws` for every exception that its KDoc names. The helpers behind `InternalEukleisApi` are for the other modules of Eukleis and do not carry it. Kotlin/Native ends a Swift or Objective-C program when a function throws an exception that it does not declare, and with `@Throws` the caller gets an error to catch. Kotlin and Java callers see no difference, because the exceptions are unchecked.

The files under `api/` do not show `@Throws`, so `checkKotlinAbi` does not notice when one goes missing. The class files do show it. `OptInTest` in `core` and `DeclaredExceptionsTest` in `hashes` read the declared exceptions from them.
