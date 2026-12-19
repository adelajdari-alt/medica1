# MEDICA Android application

Offline Persian Android app for searching the 1405 medical tariff reference.

## Data source
`app/src/main/assets/tariffs_1405.json` was generated from the user's `1405.xlsx` workbook. It contains numeric-code rows and preserves the source relative-value fields. The source workbook does not supply the monetary unit rates for professional/technical components; the calculator therefore asks the operator to enter those rates rather than inventing them.

## Build
Requires JDK 17, Android SDK platform 35/build-tools 35.0.0, and Gradle 8.9.

```bash
gradle assembleDebug
```

GitHub Actions workflow: `.github/workflows/build-apk.yml` (manual run or push).
