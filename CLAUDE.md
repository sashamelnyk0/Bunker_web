# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project state

This is a newly created IntelliJ IDEA Maven project (`org.example:bunker:1.0-SNAPSHOT`, Java 21). Right now it holds only the template `src/main/java/org/example/Main.java` entry point. It has no dependencies, no tests and no build plugins yet. Once real code exists, replace this section with a description of the architecture.

## Build & run

There is no Maven on `PATH` and no Maven wrapper (`.mvn/` is empty, there is no `mvnw`), so builds currently go through IntelliJ IDEA. To build from the command line, either install Maven or add a wrapper (`mvn wrapper:wrapper`). Then:

- Build: `mvn compile` (or `./mvnw compile`)
- Run: `mvn exec:java -Dexec.mainClass=org.example.Main`. This needs `exec-maven-plugin`. Alternatively, run `java -cp target/classes org.example.Main` after compiling.
- Tests: `mvn test`; for a single test, `mvn test -Dtest=ClassName#methodName`. This needs a test dependency such as JUnit 5 in `pom.xml` first.

## Environment

The machine runs Windows, and the user's home path contains Cyrillic characters. `project.build.sourceEncoding` is set to UTF-8, so source files should be saved as UTF-8.
