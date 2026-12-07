# Contributing to AboutLibraries

Thanks for helping improve AboutLibraries! Bug reports, fixes, and ideas are all welcome.

## Reporting issues

- Search [existing issues](https://github.com/mikepenz/AboutLibraries/issues) first.
- Use the issue template and include the library version, platform, and a minimal reproduction.
- **Security vulnerabilities:** do not open a public issue. Follow [SECURITY.md](SECURITY.md).

## Project layout

The runtime libraries (`aboutlibraries-*`) and the sample apps live in the main Gradle build. The Gradle plugin lives in a **separate Gradle build** in `plugin-build/`. Commands for one do not apply to the other.

## Building and testing

Main project:

```bash
./gradlew build                                   # build all modules
./gradlew :aboutlibraries-core:jvmTest            # core module tests
./gradlew checkKotlinAbi                          # public API (binary compatibility) check
./gradlew updateKotlinAbi                         # update the API dump after intended API changes
./gradlew :sample:android:verifyPaparazziDebug    # screenshot tests
./gradlew :sample:android:recordPaparazziDebug    # update screenshot baselines
```

Gradle plugin:

```bash
cd plugin-build
./gradlew build
./gradlew test
```

## Pull requests

- Target the `develop` branch.
- Keep changes focused; one concern per pull request.
- Add or update tests where it makes sense, and run the checks above before pushing.
- If you change public API, update the ABI dump (`updateKotlinAbi`) and mention it in the description.
- If you change UI, update the Paparazzi baselines.

### Commit messages

Commits follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/):

```
<type>(<scope>): <short description>
```

Common types: `feat`, `fix`, `chore`, `refactor`, `docs`, `test`, `ci`, `perf`, `build`.

## License

By contributing, you agree that your contributions are licensed under the project's [Apache 2.0 license](LICENSE).
