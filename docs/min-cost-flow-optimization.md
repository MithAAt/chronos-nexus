# Optimizimi i fluksit me kosto minimale

## Objektivi dhe paraqitja

`MinimumCostFlow` maksimizon sasinë e fluksit dhe, mes flukseve me të njëjtën sasi, minimizon çiftin leksikografik (penaliteti i prioritetit, kostoja e transportit). Të dy përbërësit ruhen në `BigDecimal` me mbledhje dhe zbritje ekzakte. Kapacitetet mbeten `long`. Alokuesi ruan kufizimet e inventarit, kapacitetet e përbashkëta dhe ID-të e rrugëve.

Çdo hark origjinal ka një hark të kundërt me kosto të mohuar. Të dy janë në listat e fqinjësisë reziduale dhe mbajnë kapacitetet e mbetura veçmas. Pas zgjidhjes, `findFlowPath` ndjek vetëm harqet origjinale me fluks pozitiv, në rendin e shtimit të tyre. `extract` heq minimumin e fluksit në shteg dhe i kthen kapacitetet e barasvlershme rrjetit.

## Algoritmi dhe korrektësia

```text
initialize vertex potentials to zero
if an initial arc of positive capacity has negative lexicographic cost:
    compute shortest distances from source with Bellman–Ford
    use these distances as potentials for reachable vertices
    reject a reachable negative cycle
while Dijkstra on residual arcs settles the sink:
    D = reduced distance to sink
    add min(reduced distance to v, D) - D to each vertex potential
    push the bottleneck capacity along the predecessor chain
    update both residual directions
```

Me potencialin p, kostoja e reduktuar është c(u,v) + p(u) − p(v). Pas inicializimit, ajo është jonegative te harqet e arritshme me kapacitet pozitiv. Ndryshimi është konstant për çdo shteg me të njëjtat skaje, ndaj rendi i kostove ruhet. Implementimi ruan distancën origjinale në çdo etiketë dhe përdor distancën origjinale minus potencialin e destinacionit si çelës të radhës. Kjo shmang rillogaritjen e dy potencialeve për çdo hark të provuar.

Dijkstra mbyll kërkimin kur nxjerr fundin me etiketën aktuale. Për çdo nyjë me distancë d, përditësimi është min(d,D) − D. Kështu nyjet e pashqyrtuara, përfshirë ato të paarritshme, mbajnë potencialin. Pabarazia trekëndore e distancave të reduktuara ruhet edhe pas prerjes në D, ndaj kapacitetet e reja të harqeve të kundërta të shtegut kanë kosto të reduktuar zero dhe të tjerat mbeten jonegative në pjesën e arritshme. Shtimi ruan ruajtjen e sasive në nyjat e brendshme. Optimaliteti për çdo sasi të arritur vjen nga mungesa e cikleve negative reziduale dhe nga shtimi në shtegun më të lirë. Mungesa e një shtegu shtues provon fluksin maksimal. Modeli i prodhimit fillon me kosto origjinale jonegative, kështu Bellman–Ford fillestar zakonisht kapërcehet. Modeli nuk përfshin cikle negative fillestare. Në rrjete testuese me harqe negative, ciklet negative të arritshme refuzohen. Algoritmi nuk kërkon qarkullime me kosto negative në komponentë të shkëputur.

Kur kostot janë të barabarta, radha zgjedh fundin së pari dhe pastaj indeksin më të ulët të nyjës. Një etiketë zëvendësohet vetëm nëse kostoja ulet rreptësisht. Dy harqe të barabarta drejt së njëjtës nyjë ruajnë atë që u takua e para. Kjo është deterministe. Rendi i skanimeve globalë të Bellman–Ford mund të zgjidhte një zbërthim tjetër optimal. Alokimi mund të propozojë rrugë apo dërgesa të tjera me të njëjtën kosto dhe sasi totale për një burim. Rrugët mund të konsumojnë pjesë të ndryshme të buxhetit të përbashkët mes burimeve dhe mund të kenë afate ose risqe të ndryshme për planifikuesin vijues.

## Kompleksiteti

Le të jenë N nyjet, A harqet reziduale dhe I shtimet. Më parë Bellman–Ford kushtonte deri O((I+1)NA). Tani inicializimi është O(N) në prodhim dhe deri O(N(N+A)) kur ka kosto negative fillestare, sepse çdo kalim i Bellman–Ford shqyrton listat sipas nyjës. Çdo kërkim kushton deri O(N + A log(A+1)), duke përfshirë rivendosjen e etiketave dhe hyrjet e vonuara në PriorityQueue. Zgjidhja pa kosto negative fillestare kushton deri O((I+1)(N + A log(A+1))). Hapësira mbetet O(N+A), me më shumë objekte të përkohshme për radhën. Këta kufij numërojnë operacionet dhe krahasimet. Saktësia e numrave ndikon në koston e aritmetikës. Kur alokuesi nuk ka furnizim ose kërkesë, zgjidhësi kapërcehet. Kur burimi artificial nuk ka hark aktiv dhe potencialet fillojnë nga zero, kërkimi përfundon pas inicializimit O(N) dhe shqyrtimit të listës së burimit. Efekti mesatar varet nga struktura e rrjetit dhe numri i shtimeve. Kufijtë e zbërthimit dhe numri potencialisht pseudopolinomial i shtimeve mbeten si më parë.

## Verifikimi

Shtatë teste të reja mbulojnë kosto negative dhe saktësi dhjetore, harqet e kundërta, kapacitetet, ruajtjen e sasive, harqet paralele, fundet e paarritshme, fluksin zero, barazimet dhe një optimum të njohur. Testi diferencial rikrijon 200 rrjete nga seed 2026 dhe kontrollon fluksin maksimal e të dy përbërësit e kostos kundrejt Bellman–Ford. Vlera llogaritet nga harqet origjinale pas zgjidhjes. Krahasimi i ruajtjes dhe kapaciteteve bëhet për të dy solver-at.

## Protokolli i matjeve

Përsëriten madhësitë, heap-i, timeout-et, seed-i, mostrat Monte Carlo, pesë ngjarjet dhe rendi sekuencial i PR #17. Ka një warmup SMALL dhe dy prova të matura për profil. Secila provë ka JVM të izoluar, dhe skripti kontrollon RAM-in e disponueshëm. [Protokolli dhe matjet bazë](performance-results.md)

```powershell
mvn clean test
./scripts/run-scaling.ps1 -Revision (git rev-parse HEAD) -OutputDirectory target/flow-scaling
python scripts/summarize-benchmarks.py scaling target/flow-scaling/scaling-runs.csv target/flow-summary.csv
```

`flow_relaxations` numëron relaksimet e provuara mbi harqe me kapacitet pozitiv nga etiketa të vlefshme, edhe kur distanca mbetet e njëjtë. Përfshin Bellman–Ford fillestar, kur përdoret. `flow_augmentations` numëron shtimet e përfunduara në të gjithë alokuesit e thirrur gjatë provës. Kur ka timeout, numrat janë kufij të poshtëm nga checkpoint-i i fundit dhe nuk përfshijnë kërkimin që ishte ende në punë. CSV-të historike të PR #17 nuk i kishin këta numërues. Krahasimi i numëruesve para dhe pas përdor korpusin e kufizuar të testit diferencial mbi të njëjtat grafe.

## Rezultatet para dhe pas

Tabela jep medianën dhe intervalin e dy provave të matura, pa warmup. Kohët janë në sekonda dhe heap-i i kampionuar në MiB. Totali JVM mblidhet vetëm kur përfundon puna e plotë. Koha e procesit përfshin nisjen dhe ndalimin pas afatit. CSV-të individuale ruajnë konfigurimin, RAM-in e disponueshëm dhe hash-et e skedarëve të matur.

| Profili | Solver | Statusi | Faza e fundit | Gjenerimi | Plani fillestar | Ngjarjet | Totali JVM | Procesi | Heap |
| --- | --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| SMALL | Bellman–Ford | OK / OK | COMPLETE | 0,109 (0,104–0,114) | 0,590 (0,588–0,592) | 0,618 (0,599–0,637) | 1,317 (1,290–1,343) | 1,622 (1,588–1,656) | 68,1 (67,7–68,5) |
| SMALL | Dijkstra | OK / OK | COMPLETE | 0,108 (0,098–0,119) | 0,595 (0,552–0,639) | 0,685 (0,647–0,723) | 1,389 (1,372–1,405) | 1,720 (1,666–1,773) | 67,3 (66,9–67,8) |
| MEDIUM | Bellman–Ford | TIMEOUT / TIMEOUT | EVENTS | 0,157 (0,146–0,168) | 96,765 (86,144–107,387) | — | — | 120,052 (120,044–120,060) | 78,1 (78,0–78,1) |
| MEDIUM | Dijkstra | TIMEOUT / TIMEOUT | EVENTS | 0,152 (0,147–0,158) | 110,126 (103,198–117,055) | — | — | 120,054 (120,039–120,069) | 77,5 (76,8–78,1) |
| LARGE | Bellman–Ford | TIMEOUT / TIMEOUT | INITIAL_PLAN | 0,294 (0,286–0,303) | — | — | — | 180,039 (180,037–180,040) | 139,5 (139,5–139,5) |
| LARGE | Dijkstra | TIMEOUT / TIMEOUT | INITIAL_PLAN | 0,351 (0,322–0,379) | — | — | — | 180,050 (180,042–180,059) | 141,5 (141,2–141,7) |
| EXTREME | Bellman–Ford | TIMEOUT / TIMEOUT | INITIAL_PLAN | 1,734 (1,443–2,025) | — | — | — | 240,112 (240,052–240,172) | 1067,3 (1061,6–1073,0) |
| EXTREME | Dijkstra | TIMEOUT / TIMEOUT | INITIAL_PLAN | 1,815 (1,777–1,854) | — | — | — | 240,062 (240,049–240,074) | 1094,1 (1090,0–1098,2) |

Në SMALL, të dyja provat e optimizuara ruajtën të gjitha metrikat e cilësisë të PR #17. Nga fillimi në fund, CivilizationScore kaloi nga 220,530 në 222,037, misionet e realizueshme nga 9 në 5, prioriteti nga 4 479 në 1 650, mungesat nga 182 në 188 dhe kostoja operative nga 60 në 32. U regjistruan 672 rillogaritje dhe 18 ripërdorime. Provat e ndërprera ruajnë fazat e përfunduara, ndërsa metrikat e planit të plotë mungojnë. Matjet përshkruajnë këto prova dhe nuk japin evidencë për përshpejtim fund më fund. Nuk u mat working set-i i procesit.

| Profili | Prova | Statusi | Relaksime të provuara | Augmentime | Metoda më e shpeshtë | Kampione |
| --- | ---: | --- | ---: | ---: | --- | ---: |
| SMALL | 1 | OK | 31858 | 50 | `chronosnexus.GalaxyGraph.addPlanet` | 1/1 |
| SMALL | 2 | OK | 31858 | 50 | `chronosnexus.Planet.hashCode` | 1/1 |
| MEDIUM | 1 | TIMEOUT | 5633754 | 500 | `chronosnexus.MissionScheduler.duration` | 26/76 |
| MEDIUM | 2 | TIMEOUT | 5633754 | 500 | `chronosnexus.MissionScheduler.duration` | 31/77 |
| LARGE | 1 | TIMEOUT | 269239410 | 2421 | `chronosnexus.MinimumCostFlow$Cost.compareTo` | 52/113 |
| LARGE | 2 | TIMEOUT | 349423146 | 3132 | `chronosnexus.MinimumCostFlow$Cost.compareTo` | 60/113 |
| EXTREME | 1 | TIMEOUT | 348750086 | 317 | `chronosnexus.MinimumCostFlow$Cost.compareTo` | 69/141 |
| EXTREME | 2 | TIMEOUT | 337746971 | 307 | `chronosnexus.MinimumCostFlow$Cost.compareTo` | 67/141 |

Në korpusin e kufizuar me 200 rrjete, Bellman–Ford bëri 6494 relaksime të provuara dhe 203 augmentime. Dijkstra me potenciale bëri 5079 relaksime dhe 203 augmentime. Reduktimi i relaksimeve ishte 21,8%, me të njëjtin fluks maksimal dhe të njëjtën kosto leksikografike për çdo rrjet. Numëruesit nga provat e kufizuara matin punën algoritmike dhe nuk zëvendësojnë kohën ose cilësinë në profilet e plota.

[Provat bazë të PR #17](results/scaling-runs.csv) · [Provat e optimizuara](results/flow-scaling-runs.csv) · [Medianat dhe intervalet](results/flow-scaling-summary.csv) · [Numëruesit e korpusit](results/flow-bounded-counters.csv)

LARGE dhe EXTREME ende ngecin në fluks gjatë planit fillestar. Metoda më e shpeshtë kaloi nga mbledhja e kostos në Bellman–Ford te krahasimi i kostos në Dijkstra. Kampionet japin një tregues diagnostik, ndërsa numri i relaksimeve dhe augmentimeve tregon punën e kryer deri në checkpoint. Një hetim i mëtejshëm mund të matë efektin e shumë shtimeve me shteg të shkurtër dhe të provojë aritmetikë ekzakte më kompakte me fallback në BigDecimal, me teste për overflow, kostot negative dhe krahasimin leksikografik.

## Pengesa në planifikuesin e misioneve

`MissionScheduler.duration(Route, double)` konverton kohën e pritshme dhe kryen pjesëtimin e distancës me shpejtësinë në `BigDecimal`, me rrumbullakim përpjetë. `candidates` e përdor si peshë gjatë kërkimeve me kufizime, dhe vlerësimi i itinerarit e llogarit përsëri. Shumë kandidatë me të njëjtën shpejtësi mund të përsërisin punën për të njëjtin segment.

Një PR i veçantë mund të ruajë kohëzgjatjen e segmentit sipas ID-së së rrugës dhe shpejtësisë së anijes, me jetë të kufizuar në një planifikim dhe kufi të memories. Duhet të provohen barazia numerike dhe barazimet e itinerareve, ndryshimet e shpejtësisë e të peshave, bllokimet dhe konfliktet e rezervimeve. Disponueshmëria, kapacitetet dhe rezervimet duhen rilexuar nga gjendja aktuale. Kjo qasje ruan vetëm peshën e llogaritur dhe lejon krahasimin me të njëjtat hyrje dhe buxhete.

## Kërkesat dhe hapi pasues

K5 ruan fluksin maksimal, kufizimet dhe koston leksikografike në testet e kontrolluara. K15 dokumenton kufijtë para dhe pas. K17 fiton evidencë nga reduktimi i relaksimeve në korpusin me të njëjtën zgjidhje. K1 dhe K16 mbeten pjesërisht të mbuluara në shkallë të madhe. K18 është verifikuar për SMALL dhe mbetet i hapur për profilet e tjera. Për dorëzimin, rezultatet e ndërprera dhe kufijtë duhen mbajtur në raport, edhe nëse provat përsëriten në një mjedis të autorizuar tjetër.

Dy emrat e kolonave të numëruesve u shtuan te header-i pas matjeve. Rreshtat numerikë dhe kodi i JVM-së që mati punën mbetën të njëjtë. Hash-i i harness-it në CSV identifikon versionin e ekzekutuar gjatë provave.
