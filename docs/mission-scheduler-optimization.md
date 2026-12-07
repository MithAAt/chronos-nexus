# Cache për kohëzgjatjen e segmenteve

## Çfarë matet

`MissionScheduler.candidates` llogarit peshën kohore të një segmenti gjatë kërkimit për itinerarin më të shpejtë. `testTrip` e llogarit sërish për segmentet e itinerarëve që duhet të krahasojë, përfshirë pozicionimin. Shumë kërkime përdorin të njëjtën rrugë dhe shpejtësi. Cache-i ripërdor vetëm kohëzgjatjen ekzakte të çdo segmenti, duke thirrur të njëjtën formulë `ceil(max(koha e pritshme, distanca / shpejtësia))` në `BigDecimal` kur vlera mungon.

Çdo planifikim merr tabelën e vet me deri 16 384 vende. Tabela alokohet në përdorimin e parë. Çelësi është identiteti i objektit të pandryshueshëm `Route` dhe bitët ekzaktë të shpejtësisë. Përplasja zëvendëson vendin dhe ul vetëm mundësinë e ripërdorimit. Një rrugë e ndryshuar merr objekt tjetër, edhe nëse ID-ja mbetet e njëjtë. Kërkimi lexon disponueshmërinë nga grafi, ndërsa kapacitetet, rezervimet e ngarkesës dhe inventarit kontrollohen gjatë vlerësimit. Tabela nuk ruan itinerare, rezultate të filtrave ose vendime.

Kërkimi dhe zëvendësimi i një vlere kushtojnë O(1), me shtesë O(C) hapësirë për kapacitetin C dhe deri C vlera dhjetore. Inicializimi i tabelës kushton O(C) herën e parë. Kompleksiteti asimptotik i planifikuesit mbetet i njëjtë për një C fiks. Fitimi i mundshëm vjen nga shmangia e pjesëtimit dhe rrumbullakimit të përsëritur. Të dhënat me shumë shpejtësi ose rrugë mund të shkaktojnë përplasje të shpeshta.

## Protokolli para matjeve

Në çdo variant përdoret seed 2026, 64 prova Monte Carlo, pesë ngjarje dhe një warmup SMALL e dy prova të matura për profil. JVM-të janë të veçuara dhe ekzekutohen në seri. Për çdo profil, prova e parë nis pa cache dhe e dyta nis me cache. SMALL ruan 100 planetë, 500 rrugë, 50 misione, 60 s dhe 512 MiB. MEDIUM ruan 1 000 planetë, 10 000 rrugë, 500 misione, 120 s dhe 768 MiB. LARGE dhe EXTREME mbeten matje historike sepse në PR #18 u bllokuan gjatë fluksit me kosto minimale, përpara planifikimit të misioneve.

Protokolli kontrollon barazinë e planeve në teste dhe metrikat e cilësisë së planeve të disponueshme në prova. Për vendimin e aktivizimit, matja kryesore është koha e planit fillestar MEDIUM. Cache-i aktivizohet vetëm nëse MEDIUM përfundon të dyja provat që më parë arrinin timeout, ose nëse plani fillestar është më i shpejtë në të dy çiftet dhe mediana bie të paktën 10%. Në të dyja rastet duhet të ruhet korrektësia dhe SMALL duhet të përfundojë brenda buxhetit të tij. Me dy prova, koha mbetet evidencë për këtë skenar dhe mjedis.

```powershell
mvn clean test
./scripts/run-scheduler-benchmark.ps1 -Revision (git rev-parse HEAD) -OutputDirectory target/scheduler-runs
python scripts/summarize-benchmarks.py scheduler target/scheduler-runs/scheduler-runs.csv target/scheduler-summary.csv
```

Çdo hit shmang një llogaritje të kohëzgjatjes. Çdo miss kryen formulën, edhe kur tabela është e çaktivizuar. Numëruesit publikohen pas çdo misioni të vlerësuar. Matjet në timeout mbulojnë vetëm fazat dhe numëruesit që arritën deri te pika e fundit e raportimit. Heap-i i procesit është kampionuar, ndërsa numri i vendeve mat kufirin e tabelës.

Testi i integruar krahason caktimet, refuzimet, itineraret, inventarët, parashikimet, investimet dhe pikët përpara dhe pas pesë ngjarjeve. Koha e matur dhe termi `COMPUTATIONAL_COST` ndryshojnë nga një ekzekutim në tjetrin. Ato maten më vete dhe pesha e kostos kompjuterike në CivilizationScore është zero në këtë skenar.

## Rezultatet dhe vendimi

Tabela jep medianën dhe intervalin e dy provave, pa warmup. Kohët janë në sekonda dhe heap-i i kampionuar në MiB.

| Profili | Varianti | Statusi dhe faza | Plani fillestar | Ngjarjet | Totali JVM | Procesi | Heap |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| SMALL | uncached | OK/COMPLETE · OK/COMPLETE | 0,511 (0,507–0,515) | 0,557 (0,555–0,559) | 1,152 (1,146–1,157) | 1,426 (1,423–1,428) | 67,8 (67,8–67,9) |
| SMALL | cached | OK/COMPLETE · OK/COMPLETE | 0,494 (0,457–0,531) | 0,536 (0,517–0,556) | 1,122 (1,065–1,179) | 1,438 (1,418–1,459) | 66,9 (66,9–66,9) |
| MEDIUM | uncached | TIMEOUT/INITIAL_PLAN · TIMEOUT/INITIAL_PLAN | — | — | — | 120,049 (120,040–120,058) | 76,8 (76,8–76,8) |
| MEDIUM | cached | TIMEOUT/EVENTS · TIMEOUT/EVENTS | 106,048 (104,143–107,953) | — | — | 120,060 (120,048–120,071) | 78,7 (78,7–78,7) |

| Profili | Prova | Varianti | Hits | Misses | Vendet e alokuara | Metoda më e shpeshtë | Kampione |
| --- | ---: | --- | ---: | ---: | ---: | --- | ---: |
| SMALL | 1 | uncached | 0 | 303365 | 0 | `chronosnexus.DatasetGenerator.generate` | 1/1 |
| SMALL | 1 | cached | 288570 | 14795 | 16384 | `chronosnexus.DatasetGenerator.generate` | 1/1 |
| SMALL | 2 | cached | 288570 | 14795 | 16384 | `chronosnexus.DatasetGenerator.generate` | 1/1 |
| SMALL | 2 | uncached | 0 | 303365 | 0 | `chronosnexus.DatasetGenerator.generate` | 1/1 |
| MEDIUM | 1 | uncached | 0 | 87323452 | 0 | `chronosnexus.MissionScheduler.duration` | 30/76 |
| MEDIUM | 1 | cached | 74913086 | 38818924 | 16384 | `chronosnexus.MissionScheduler.lambda$candidates$9` | 24/76 |
| MEDIUM | 2 | cached | 72455106 | 37431291 | 16384 | `chronosnexus.RoutePlanner.findRoute` | 36/76 |
| MEDIUM | 2 | uncached | 0 | 81110490 | 0 | `chronosnexus.RoutePlanner.findRoute` | 27/76 |

Në SMALL, të dyja provat me cache shmangën 288 570 llogaritje secila (95,1%) nga 303 365 kërkesa. Të katër provat ruajtën të gjitha metrikat e cilësisë të raportuara dhe planet u përputhën në testin e pesë ngjarjeve. CivilizationScore shkoi nga 220,530 në 222,037, misionet e realizueshme nga 9 në 5, prioriteti nga 4 479 në 1 650 dhe mungesat nga 182 në 188. Mediana e punës në JVM ra nga 1,152 në 1,122 s, ndërsa mediana e procesit u rrit nga 1,426 në 1,438 s.

Në MEDIUM, varianti me cache arriti ngjarjet në të dyja provat, kurse varianti pa cache u ndal gjatë planit fillestar. Të dy planet fillestare të përfunduara dhanë 78 misione të realizueshme, prioritet 27 891, mungesë 1 852, kosto operative 610 dhe CivilizationScore 270,942. Nuk ka një plan fillestar të përfunduar pa cache në këto dy prova, prandaj cilësia MEDIUM nuk mund të krahasohet drejtpërdrejt. Asnjë provë MEDIUM nuk përfundoi pesë ngjarjet. Numri i hits dhe misses te provat e ndërprera mbulon punë të ndryshme dhe duhet lexuar deri te checkpoint-i përkatës.

**Cache-i mbetet i çaktivizuar për përdorimin standard.** Kursimi i llogaritjeve dhe kalimi në fazën EVENTS japin evidencë për reduktimin e punës, por MEDIUM ende arrin timeout dhe mungojnë dy kohë të matshme të planit fillestar pa cache. Krahasuar me medianën historike 110,126 s të PR #18, mediana me cache 106,048 s është rreth 3,7% më e ulët në matje të ekzekutuara në kohë të ndryshme. Eksperimenti nuk plotëson kriterin e aktivizimit.

K6 ruan sjelljen në testet krahasuese. K15 dhe K17 marrin evidencën e kufirit të tabelës dhe llogaritjeve të shmangura. K1 dhe K16 mbeten pjesërisht të mbuluara në shkallë të madhe. K18 u verifikua për SMALL, ndërsa MEDIUM ende tejkalon afatin. LARGE dhe EXTREME nuk u riekzekutuan. Rezultatet e tyre historike qëndrojnë në raportin e fluksit. [Matjet e PR #18](min-cost-flow-optimization.md#rezultatet-para-dhe-pas)

[Provat e reja](results/scheduler-runs.csv) · [Medianat dhe intervalet](results/scheduler-summary.csv)
