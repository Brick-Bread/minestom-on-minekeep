# Building the jar

JarSwap runs `java -jar custom.jar`. So the jar needs a `Main-Class` in its manifest, and has to find its libraries. Both ways below are in [`starter/build.gradle.kts`](../starter/build.gradle.kts), and both were tested.

## Everything in one file

The easiest to upload. With the [Shadow](https://gradleup.com/shadow/) plugin:

```kotlin
plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

tasks.shadowJar {
    archiveFileName.set("custom.jar")
    manifest.attributes("Main-Class" to "starter.Main")
    mergeServiceFiles()
}
```

`mergeServiceFiles()` matters: several libraries have files with the same name in `META-INF/services`, and without it only one of them stays. Don't use `minimize()` with Minestom, because it can take out classes that are only looked up by name.

With Maven, the Shade plugin does the same, with `ManifestResourceTransformer` for the main class and `ServicesResourceTransformer` for the services.

## A small jar and a folder of libraries

Better when you update often: after the first time you only upload your own small jar. The manifest names the libraries, from where the jar is:

```kotlin
tasks.jar {
    val libraries = configurations.runtimeClasspath
    inputs.files(libraries)
    manifest.attributes("Main-Class" to "starter.Main")
    doFirst { manifest.attributes("Class-Path" to libraries.get().joinToString(" ") { "custom-lib/${it.name}" }) }
}
```

`./gradlew :starter:thin` puts both into `starter/build/thin/`. Upload all of it.

## Without a jar to run

Set `jar=` in `jarswap.properties`, and say in `args` what Java should start. This is how NeoForge starts, and it works for a class path too:

```properties
jar=
args=-cp "my-server.jar:lib/*" com.example.Main nogui
```

## Other languages

Kotlin, Scala, Groovy and Clojure make jars like Java does. The language's own library has to be in the jar or next to it, which Shadow does by itself. In Kotlin, a `fun main()` in `Main.kt` is the class `MainKt`.

A server that isn't written for Java, such as one in Rust or Go, isn't a jar. JarSwap doesn't cover those.

## Things that go wrong

| Message | Reason |
| --- | --- |
| `no main manifest attribute` | There is no `Main-Class`. You probably uploaded the plain jar and not the one from Shadow |
| `NoClassDefFoundError` | The libraries aren't in the jar, or `custom-lib/` is missing |
| `UnsupportedClassVersionError` | The jar was built for a newer Java than the panel is set to |
| `Invalid signature file digest` | A signed library was packed into the jar. Leave out `META-INF/*.SF`, `*.DSA` and `*.RSA` |
