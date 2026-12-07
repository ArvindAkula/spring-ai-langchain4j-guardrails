# Contributing

Thanks for your interest in Spring AI LangChain4j Guardrails. Questions, bug reports, ideas and pull requests are all
welcome, and you don't need to be an expert in Spring AI or LangChain4j to help.

* [Code of Conduct](#code-of-conduct)
* [Reporting security vulnerabilities](#reporting-security-vulnerabilities)
* [Questions and issues](#questions-and-issues)
* [Pull requests](#pull-requests)
* [Building from source](#building-from-source)
* [Code style](#code-style)
* [Design rules](#design-rules)
* [Versioning and compatibility](#versioning-and-compatibility)

## Code of Conduct

This project follows the [Spring Code of Conduct](https://github.com/spring-projects/.github/blob/main/CODE_OF_CONDUCT.md).
By taking part, you agree to uphold it.

## Reporting security vulnerabilities

This is a security library, so please **don't open a public issue** for a vulnerability, including a bypass of the
guardrail that lets an injection reach the model. Report it privately through the repository's
**Security → Report a vulnerability** form instead. We'll acknowledge it, agree a fix and a disclosure date with you,
and credit you if you'd like.

Prompts that the pattern-based detector simply doesn't recognise are a known limitation of pattern matching, not a
vulnerability in this project. Report those as an ordinary issue (or upstream to
[LangChain4j](https://github.com/langchain4j/langchain4j), which owns the patterns).

## Questions and issues

* **Questions:** open an [issue](https://github.com/ArvindAkula/spring-ai-langchain4j-guardrails/issues) and say what
  you're trying to do.
* **Bugs:** search the existing issues first. A good report includes the versions of this project, Spring AI,
  Spring Boot and LangChain4j, how the advisor is configured, what you expected and what happened. A failing test or a
  minimal project helps most. Never paste real user prompts or API keys.
* **Ideas:** for anything larger than a small fix, such as a new guardrail type or screening retrieved documents or tool
  results, open an issue to agree the design before writing code. The [README](README.md#scope-and-limitations) lists
  the areas that are open.

## Pull requests

1. Fork the repository and create a branch from `main`.
2. Keep each pull request to one change, and include tests for it (see below).
3. Run `mvn verify` and make sure it passes.
4. Sign off every commit to certify the [Developer Certificate of Origin](https://developercertificate.org/), as Spring
   projects do. `git commit -s` adds the trailer for you:

   ```
   Signed-off-by: Your Name <you@example.com>
   ```

   Use your real name and an email address you control (your GitHub noreply address is fine).
5. Open the pull request against `main`, describe what changed and why, and link the issue it addresses.

### Commit messages

Write a short summary line in the imperative mood ("Add output guardrail advisor", not "Added…"), a blank line, then
the why if it isn't obvious. Reference issues as `Closes #123`.

### Tests

Every change to behaviour needs a test. Tests must not call a real model provider or need an API key: use a stand-in
`ChatModel` such as `RecordingChatModel` and drive it through a real `ChatClient`, so the advisor runs inside Spring
AI's actual advisor chain. When a change affects rejections, assert that the model was **not** called, and cover both the
call and the streaming path.

## Building from source

You need JDK 17 or later and Maven 3.9 or later.

```bash
mvn verify
```

This builds the library, runs its tests and runs the example app's tests. To run the example against a real model,
see the [README](README.md#example-app).

## Code style

Match the code around you. In particular:

* Tabs for indentation, following Spring's conventions.
* The Apache 2.0 license header at the top of every Java source file.
* Import order: `java.*`, then third-party, then `org.springframework.*`, then static imports. No wildcard imports.
* Public types and members have Javadoc that explains behaviour, not just the name.
* Nullability is declared with JSpecify; packages are `@NullMarked`.

## Design rules

These are deliberate and protect users; changes that weaken them need an issue and agreement first.

* **Fail closed.** If a guardrail throws or returns no result, the request is not sent to the model.
* **Rejected input goes nowhere.** It never reaches the model, chat memory, or advisors ordered after the guardrail.
* **Never log user input.** Log guardrail names and outcomes only, at any level.
* **Rejections are explicit.** Either an exception or a reply marked as a Spring AI `GuardrailRefusal`, never something
  that looks like a model answer.
* **Don't block the event loop.** Streaming screening stays lazy and off the caller's thread.

## Versioning and compatibility

The project follows [semantic versioning](https://semver.org/). While it is `0.x`, minor versions may change the API.
Each release states the Spring AI, Spring Boot and LangChain4j versions it was built and tested against in the
[README compatibility table](README.md#compatibility); update that table when you change a dependency version.

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](LICENSE).
