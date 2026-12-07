# Chronos Nexus

Projekt individual për lëndën Dizajni dhe Analiza e Algoritmeve. Chronos Nexus planifikon rrugët, furnizimet, misionet dhe investimet në një graf galaktik dinamik. Ai raporton ndikimin e ngjarjeve dhe pasigurisë në një plan të integruar.

## Nisja e shpejtë

Përdor **JDK 21** dhe **Maven**. Nga PowerShell në dosjen me `pom.xml`:

```powershell
java -version
mvn -version
mvn clean test
java -cp target/classes chronosnexus.Main
java -cp target/classes chronosnexus.CivilizationDemo
```

`Main` afishon 5 planetë dhe 7 rrugë të orientuara. `CivilizationDemo` afishon planin para dhe pas bllokimit të një rruge, misionet, investimet e propozuara, riskun dhe vendimet e ripërdorura. Në IntelliJ IDEA hap projektin Maven, cakto JDK 21 dhe ekzekuto metodën `main` të secilës klasë. [Hapat për IntelliJ dhe skenari i mbrojtjes](docs/defense-guide.md)

## Dokumentet e dorëzimit

- Problemi, arkitektura, CivilizationScore, pseudokodi, korrektësia dhe kompleksiteti. [Raporti teknik](docs/final-report.md)
- Kërkesat origjinale, kriteret e pranimit, Java, testet, matjet dhe kufizimet. [Matrica K1–K18](docs/requirements-audit.md)
- Komandat, shembujt numerikë, K14 dhe pyetjet e mbrojtjes. [Udhëzuesi](docs/defense-guide.md)
- Historiku i fazave dhe checklist-a. [Roadmap](docs/ROADMAP.md)

## Matjet dhe kufijtë

SMALL e përfundoi ciklin me pesë ngjarje brenda buxhetit lokal. MEDIUM, LARGE dhe EXTREME arritën timeout në provat e shkallëzimit. Cache-i i planifikuesit mbetet i çaktivizuar si parazgjedhje. K1 dhe K16 mbeten të pjesshme në shkallë të madhe, K18 është verifikuar vetëm për SMALL dhe K14 paraqitet si kandidat për mbrojtje personale. [Matjet bazë](docs/performance-results.md) · [Fluksi](docs/min-cost-flow-optimization.md) · [Cache-i](docs/mission-scheduler-optimization.md) · [CSV-të](docs/results/)

Për një provë SMALL nga e njëjta dosje pas testeve, përdor një shteg të ri për CSV-në:

```powershell
java -cp target/classes chronosnexus.DatasetBenchmark SMALL 2026 64 (git rev-parse HEAD) target/submission-small.csv
```
