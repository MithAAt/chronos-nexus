# Udhëzime për zhvillimin e Chronos Nexus

## Degët dhe publikimi

1. Kontrollo `git status --short --branch` dhe degën aktuale. Ndalo dhe raporto kur ka ndryshime të papritura, konflikte, paqartësi me ndikim në korrektësi ose dështime testesh.
2. Fillo çdo detyrë nga `main` i përditësuar me `git pull --ff-only`. Krijo degë të veçantë dhe zhvillo aty. Mbaj një objektiv të matshëm për çdo Issue.
3. Mbaje ndryshimin brenda objektivit të miratuar. Ruaj sjelljen ekzistuese dhe shto teste për sjelljen e re.
4. Ekzekuto `mvn clean test` me JDK 21. Kur ndryshon demoja ose grafi, ekzekuto edhe `java -cp target/classes chronosnexus.Main` dhe kontrollo daljen. Rishiko skedarët e rinj dhe diff-in me `git diff --check`.
5. Pas miratimit për commit, shto vetëm skedarët e rishikuar dhe kontrollo `git diff --cached` e `git diff --cached --check`. Shkruaj mesazhin e commit-it në anglisht, me folje veprimi.
6. Bëj push vetëm në degën e detyrës kur autorizohet. Përgatit Pull Request drejt `main` me përmbledhjen, testet, kërkesat e mbuluara dhe kufizimet. Për merge kërko miratim dhe përdor Pull Request-in. Shmang force push, komandat destruktive dhe push direkt në `main`.
7. Pas merge-it të miratuar, përditëso `main`, verifiko integrimin dhe planifiko detyrën pasuese nga [roadmap-i](docs/ROADMAP.md).

## Korrektësia dhe dokumentimi

- Përdor [kërkesat dhe kriteret](docs/requirements.md) kur përcakton objektivin dhe evidencën. Shëno mbulimin e pjesshëm kur mungon evidenca për ndonjë kriter.
- Për çdo algoritëm dokumento kërkesat, arsyen e zgjedhjes, pseudokodin, strukturat e të dhënave, argumentin e korrektësisë ose kufijtë e garantuar, kompleksitetin kohor dhe hapësinor, testet normale, kufitare dhe regresive, kufizimet dhe rezultatet eksperimentale. Dallo analizën teorike nga matjet.
- Përdor Java 21, Maven dhe JUnit Jupiter. Ruaj komanda dhe të dhëna sintetike që lejojnë riprodhimin e provave. Përjashto kredencialet, të dhënat personale, dokumentet private dhe lidhjet private nga ndryshimet e publikuara.
- Shkruaj kodin, mesazhet Git dhe përshkrimet e PR-ve në anglisht. Raporto në shqip çfarë ndryshoi, skedarët dhe metodat, testet, kërkesat e mbuluara, degën, commit-in, PR-në dhe hapin e radhës. Trego çfarë verifikoi Codex dhe çfarë mbetet për miratim ose veprim manual.
