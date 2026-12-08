# Contributing

```bash
git clone https://github.com/Abolfazlrwm/hesab && cd hesab
./gradlew testDebugUnitTest lintDebug assembleDebug   # JDK 17 + Android SDK 35
./gradlew recordRoborazziDebug                       # screenshots → app/build/outputs/roborazzi
```

- **A bank message is not recognised?** That belongs to the parser: open an issue with an anonymised sample in
  [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir) (its demo has a one-click anonymiser).
- Keep the app offline: never add a dependency that needs network access. CI rejects APKs that request it.
- Commits follow [Conventional Commits](https://www.conventionalcommits.org/); update `CHANGELOG.md` under *Unreleased*.
