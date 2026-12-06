# Protokolli i eksperimenteve

Para matjes caktohet një provë SMALL për kontroll dhe nxehje të mjedisit, e përjashtuar nga përmbledhja, pastaj dy përsëritje të matura për secilin profil. Çdo provë nis me JVM fëmijë të re, ndaj nuk trashëgon nxehjen JIT. Rendi është SMALL, MEDIUM, LARGE, EXTREME, gjithmonë sekuencial. Seed 2026, 64 prova Monte Carlo dhe pesë ngjarjet ruhen. Afatet dhe kufijtë e heap-it janë 60 s/512 MiB, 120 s/768 MiB, 180 s/1024 MiB dhe 240 s/2048 MiB. Kontrolli i RAM-it kryhet për çdo provë. Medianat dhe skajet llogariten nga vlerat e vëzhguara dhe mungesat gjatë ndërprerjes mbeten të shënuara.


## Rishfaqja e matjeve

Nga rrënja e repository-t, me JDK 21 dhe Maven:

```powershell
mvn clean test
$revision = git rev-parse HEAD
./scripts/run-scaling.ps1 -Revision $revision -OutputDirectory target/scaling-repeat
java -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -cp "target/classes;target/test-classes" chronosnexus.AlgorithmBenchmark $revision |
    Set-Content -Encoding utf8 target/algorithm-runs.csv
python scripts/summarize-benchmarks.py scaling target/scaling-repeat/scaling-runs.csv target/scaling-summary.csv
python scripts/summarize-benchmarks.py comparison target/algorithm-runs.csv target/algorithm-summary.csv
```

Ekzekuto krahasimet e kufizuara pasi të kenë përfunduar proceset e shkallëzimit. Për shkallëzimin, `total_ns` mbledh gjenerimin, planifikimin dhe të pesë përditësimet në JVM fëmijë. `process_wall_ns` mat kohën e procesit, përfshirë nisjen dhe, kur ka timeout, ndalimin. Heap-i kampionohet afërsisht çdo 10 ms dhe në kalimet e fazave. Nuk u mblodh peak working set i procesit. Heap-i Java dhe RSS-ja përfaqësojnë madhësi të ndryshme. Rreshtat me timeout përmbajnë vetëm fazat e përfunduara dhe kulmin e heap-it deri te pika e fundit e raportimit. Fushat bosh nënkuptojnë matje të papërfunduara. Një kampion i stack-ut afërsisht çdo sekondë regjistron metodën e parë të projektit në thread-in kryesor. Frekuenca e saj ndihmon diagnostikimin. Ajo nuk është përqindje e saktë e kostos së procesorit.

Për krahasimet u caktuan tre çifte nxehjeje dhe nëntë çifte të matura, duke alternuar rendin e varianteve në një JVM të dedikuar. Gjenerimi i hyrjeve dhe ndërtimi i planit fillestar janë jashtë kohëmatjes së krahasimit. Matja e memories për krahasimet përdor byte të alokuara në thread-in matës si tregues të punës së alokimit. Kjo nuk mat memorien e gjallë ose working set-in. Kohët raportohen me medianë dhe interval të vëzhguar, pa pretendime statistikore nga kjo mostër.

### Bazat e krahasimit

- **Dijkstra.** Dy bërthama eksperimentale ndajnë listën e fqinjësisë, distancat, relaksimin, rregullin e barazimit dhe ndalimin te destinacioni. Ndryshon vetëm struktura e përzgjedhjes së nyjës së radhës. Krahasimi përdor nga 24 çifte në SMALL dhe MEDIUM me seed 2026. Tregon nyjet e vendosura dhe inspektimet e skanimit ose krahasimet e heap-it. Këto dy operacione kanë kosto të ndryshme. Kontrolli JUnit vërteton distancën ndaj `RoutePlanner` të prodhimit edhe pas bllokimit, ndërsa testet ekzistuese kontrollojnë itineraret dhe orientimin.
- **Riplanifikimi.** Baza e plotë dhe algoritmi inkremental përdorin të njëjtin planifikues dhe skenarë të rikrijuar. Maten misionet e provuara dhe të ripërdorura, përfshirë punën shtesë kur aktivizohet baza e plotë. Cilësia jepet si misione të realizueshme, prioritet, kosto operative dhe mungesë.
- **Knapsack.** Të dy variantet përdorin të njëjtën tabelë të rrallë sipas kostos dhe të njëjtat kalime 0/1 mbi 20 kandidatë e buxhet 40. Variantit të parë i shtohet vetëm heqja e gjendjeve të dominuara. Maten kalimet e provuara dhe shuma e gjendjeve të ruajtura pas çdo hapi, përfshirë gjendjen fillestare. Përfitimi dhe kostoja kontrollohen ndaj optimizuesit të prodhimit.

### Kompleksiteti i zbatimeve kryesore

| Komponenti | Koha teorike | Hapësira |
| --- | --- | --- |
| Gjeneratori dhe grafi | Gjenerimi O(V + E + M) e pritshme | O(V + E + M), ku M është numri i misioneve hyrëse |
| Dijkstra | PriorityQueue O(V + E log(E+1)) me kërkime të pritshme në hartë, skanimi O(V² + E) | Lista e grafit O(V+E). Puna shtesë O(V+E) me hyrje të vonuara në heap, O(V) me skanim |
| Min-Cost Flow | Deri O((I+1)NA) me I shtime, N nyje dhe A harqe në rrjetin rezidual | O(N+A) plus propozimet |
| Planifikuesi Greedy | Deri O(M log M + MS(V + E log(E+1) + B)), me S anije dhe B punë rezervimi për provë | O(M+S+V+E) plus itineraret |
| Knapsack | Deri O(n F log(F+1)), pseudopolinomial sipas buxhetit. Për F gjendje të ruajtura dhe n kandidatë | O(n+F+T), me T lidhje të rindërtimit dhe kufirin e gjendjeve |
| Monte Carlo | O(NL) për N prova dhe L segmente | O(L), me statistika në rrjedhë |
| Riparimi selektiv | Indeksi O(M+L). Validimi mund të ketë O(M²) për inventarë të përbashkët. Kërkimi Greedy bëhet për misionet e liruara. Fallback mund të shtojë një provë të plotë. | O(M+L+S+V+E) plus inventarët dhe rezultatet |

Kufijtë e grafit numërojnë operacionet; aritmetika me saktësi arbitrare mund të ketë kosto shtesë. Rasti më i mirë për rutimin është origjina e barabartë me destinacionin. Për fluksin, mungesa e furnizimit ose kërkesës shmang optimizimin. Për Knapsack, kur të gjithë kandidatët e dobishëm hyjnë në buxhet, optimizuesi e zgjidh pa ndërtuar frontin. Për Monte Carlo, një segment që dështon me siguri mbyll vlerësimin pas kontrollit të itinerarit. Nuk supozohet një shpërndarje teorike hyrjesh për rastin mesatar; medianat eksperimentale përshkruajnë rastet e matura.

K14 mbetet kontribut i propozuar. Riparimi ruan caktimet e vlefshme dhe rezervimet e tyre, përdor indeks të kundërt dhe përhap ndikimin te misionet pasuese. Baza liron caktimet opsionale dhe i rillogarit bashkë. Dokumenti i algoritmit shpjegon vendimet që studenti duhet të kuptojë dhe të miratojë. [Shembulli për mbrojtje](incremental-replanning.md)

## Rezultatet e shkallëzimit

Mjedisi ishte Windows 10 x64, Liberica JDK 21.0.10, Intel Core i5-7300U me 4 procesorë logjikë dhe rreth 15,85 GiB RAM fizik. RAM-i i disponueshëm para provave ishte 4.32–5.05 GiB. Proceset fëmijë përdorën Serial GC dhe `ActiveProcessorCount=2`. Formati është medianë (minimum–maksimum), me dy prova të matura për profil. Koha është në sekonda dhe heap-i në MiB.

| Profili | Statusi | Faza e fundit | Gjenerimi | Plani fillestar | Ngjarjet | Totali JVM | Procesi | Heap i kampionuar |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| SMALL | OK / OK | COMPLETE | 0.109 (0.104–0.114) | 0.590 (0.588–0.592) | 0.618 (0.599–0.637) | 1.317 (1.290–1.343) | 1.622 (1.588–1.656) | 68.1 (67.7–68.5) |
| MEDIUM | TIMEOUT / TIMEOUT | EVENTS | 0.157 (0.146–0.168) | 96.765 (86.144–107.387) | — | — | 120.052 (120.044–120.060) | 78.1 (78.0–78.1) |
| LARGE | TIMEOUT / TIMEOUT | INITIAL_PLAN | 0.294 (0.286–0.303) | — | — | — | 180.039 (180.037–180.040) | 139.5 (139.5–139.5) |
| EXTREME | TIMEOUT / TIMEOUT | INITIAL_PLAN | 1.734 (1.443–2.025) | — | — | — | 240.112 (240.052–240.172) | 1067.3 (1061.6–1073.0) |

Të dyja provat SMALL dhanë të njëjtat rezultate. Nga gjendja fillestare te ajo pas pesë ngjarjeve, misionet e realizueshme kaluan nga 9 në 5, prioriteti i mbuluar nga 4479 në 1650, mungesat nga 182 në 188 njësi, kostoja operative nga 60.0 në 32.0 dhe CivilizationScore nga 220.530 në 222.037. Numërimi përgjatë pesë ngjarjeve dha 672 vendime të rillogaritura dhe 18 të ripërdorura, duke përfshirë propozimet parandaluese dhe punën e fallback-ut. Numrat e cilësisë emetohen pas pesë ngjarjeve, prandaj edhe cilësia e planit fillestar mbetet bosh në CSV kur prova ndërpritet gjatë ngjarjeve.

[Provat e shkallëzimit](results/scaling-runs.csv) · [Medianat dhe intervalet](results/scaling-summary.csv)

### Diagnostikimi i ndërprerjeve

- MEDIUM 1 gjatë `EVENTS`: `chronosnexus.MissionScheduler.duration` në 30/77 kampione të vlefshme.
- MEDIUM 2 gjatë `EVENTS`: `chronosnexus.MissionScheduler.duration` në 33/76 kampione të vlefshme.
- LARGE 1 gjatë `INITIAL_PLAN`: `chronosnexus.MinimumCostFlow$Cost.add` në 68/114 kampione të vlefshme.
- LARGE 2 gjatë `INITIAL_PLAN`: `chronosnexus.MinimumCostFlow$Cost.add` në 79/114 kampione të vlefshme.
- EXTREME 1 gjatë `INITIAL_PLAN`: `chronosnexus.MinimumCostFlow$Cost.add` në 77/143 kampione të vlefshme.
- EXTREME 2 gjatë `INITIAL_PLAN`: `chronosnexus.MinimumCostFlow$Cost.add` në 84/145 kampione të vlefshme.

Në MEDIUM, planifikuesi Greedy llogarit në mënyrë të përsëritur kohën e segmenteve me `BigDecimal` gjatë kërkimeve të kufizuara dhe vlerësimit të itinerarit. Një eksperiment i veçantë mund të krahasojë ruajtjen e peshave të pandryshuara për çiftin rrugë–shpejtësi. Filtrat e rezervimeve dhe disponueshmërisë duhet të vazhdojnë të llogariten mbi gjendjen aktuale.

Për Min-Cost Flow, kërkimi aktual skanon rrjetin rezidual me Bellman–Ford për çdo shtim deri në `O(NA)` për kërkim. Relaksimi krijon dy shuma `BigDecimal` për koston leksikografike. Skanimi i përsëritur dhe objektet e krijuara përputhen me kampionet e vëzhguara. Kandidati për një PR të veçantë është fluksi me potenciale dhe Dijkstra mbi kostot e reduktuara, duke ruajtur formulën e kostos, kufizimet dhe rendin e prioriteteve. Kërkohet barazi me zgjidhjen e saktë në skenarë të vegjël, teste për harqet e kundërta dhe matje para/pas me të njëjtin protokoll. Kjo fazë ruan implementimet dhe jep bazën e matur para optimizimit.

## Krahasimet e algoritmeve

Koha dhe alokimet jepen si medianë (minimum–maksimum). Për Dijkstra, gjendjet janë nyje të vendosura, puna është numër krahasimesh në heap ose inspektimesh lineare dhe cilësia është shuma e distancave / pyetjet e paarritshme. Për Knapsack, gjendjet janë kumulative, puna është kalime dhe cilësia është përfitim / kosto. Për riplanifikimin, gjendjet janë ripërdorime, puna është rillogaritje dhe cilësia është misione / prioritet / kosto / mungesë / mënyrë.

| Algoritmi | Skenari | Varianti | Koha ms | KiB të alokuara | Gjendje | Punë | Cilësi |
| --- | --- | --- | ---: | ---: | ---: | ---: | --- |
| dijkstra | SMALL | priority_queue | 1.071 (0.796–1.130) | 106.2 (106.2–106.2) | 1193 | 8925 | 642 / 0 |
| dijkstra | SMALL | linear_scan | 0.712 (0.632–0.806) | 60.1 (60.1–60.8) | 1193 | 119300 | 642 / 0 |
| dijkstra | MEDIUM | priority_queue | 20.004 (6.537–25.925) | 1213.5 (757.4–1213.5) | 14619 | 171794 | 3878 / 0 |
| dijkstra | MEDIUM | linear_scan | 31.547 (22.163–39.825) | 213.4 (213.4–669.4) | 14619 | 14619000 | 3878 / 0 |
| knapsack | 20-items-budget-40 | pruned | 1.089 (0.435–7.212) | 22.3 (22.3–22.5) | 308 | 231 | 184 / 39 |
| knapsack | 20-items-budget-40 | unpruned | 0.779 (0.525–9.410) | 29.2 (29.2–29.2) | 573 | 416 | 184 / 39 |
| replanning | local | incremental | 1.934 (1.345–3.106) | 48.2 (48.2–48.2) | 1 | 2 | 3 / 21 / 12.0 / 0 / INCREMENTAL |
| replanning | local | full | 2.084 (1.660–3.144) | 62.1 (62.1–62.1) | 0 | 3 | 3 / 21 / 12.0 / 0 / FULL |
| replanning | capacity | incremental | 1.149 (0.964–1.248) | 47.0 (47.0–47.0) | 0 | 3 | 1 / 9 / 4.0 / 0 / FALLBACK_FULL |
| replanning | capacity | full | 0.917 (0.760–1.066) | 34.2 (34.2–35.5) | 0 | 2 | 1 / 9 / 4.0 / 0 / FULL |
| replanning | opportunity | incremental | 0.414 (0.278–0.454) | 10.9 (10.9–10.9) | 1 | 0 | 1 / 9 / 12.0 / 0 / INCREMENTAL |
| replanning | opportunity | full | 0.522 (0.389–1.117) | 20.2 (20.2–20.8) | 0 | 1 | 1 / 9 / 2.0 / 0 / FULL |
| replanning | inventory | incremental | 1.072 (0.802–1.563) | 32.0 (32.0–32.0) | 0 | 2 | 0 / 0 / 0 / 4 / FALLBACK_FULL |
| replanning | inventory | full | 0.745 (0.623–1.175) | 19.4 (19.4–19.4) | 0 | 1 | 0 / 0 / 0 / 4 / FULL |

[Provat e krahasimit](results/algorithm-runs.csv) · [Medianat dhe intervalet](results/algorithm-summary.csv)

Dijkstra dha të njëjtën distancë për çdo pyetje në kontrollin JUnit ndaj implementimit të prodhimit. PriorityQueue pati medianë më të ulët në MEDIUM dhe medianë më të lartë në SMALL, me më shumë byte të alokuara në të dy profilet. Knapsack ruajti optimumin 184 me kosto 39. Krasitja uli gjendjet e ruajtura nga 573 në 308 dhe kalimet nga 416 në 231, rreth 44%, ndërsa mediana e kohës u rrit nga 0,779 ms në 1,089 ms.

Riparimi selektiv në skenarin lokal rillogariti 2 vendime kundrejt 3 me bazën dhe ruajti të njëjtën cilësi. Te mundësia e re, ruajti caktimin pa rillogaritje, me kosto 12 kundrejt 2. Te kapaciteti dhe inventari, riparimi tentoi punë shtesë përpara se të përdorte bazën e plotë, me cilësi të barabartë. Ky është kompromisi i K14 për ruajtjen e një plani ende të vlefshëm.

## Statusi akademik

| Kërkesa | Evidenca e kësaj faze |
| --- | --- |
| K1 | Gjenerimi u verifikua në të katër madhësitë. Ekzekutimi i plotë me pesë ndryshime dinamike u mat vetëm në SMALL. Mbulim i pjesshëm në shkallë të madhe. |
| K3 | Testet e rutimit dhe krahasimi i kufizuar japin evidencë për saktësinë, drejtimin, disponueshmërinë dhe punën e dy fronteve. |
| K14 | Strategjia e propozuar u krahasua me bazën e plotë. Mbetet për miratimin dhe shpjegimin nga studenti gjatë mbrojtjes. |
| K15 | Tabela teorike dhe dokumentet e algoritmeve japin kufijtë e kohës dhe hapësirës. Matjet plotësojnë analizën me raste konkrete. |
| K16 | U matën të katër madhësitë. Cilësia dhe cikli i plotë u matën vetëm për SMALL. Mbulim i pjesshëm. |
| K17 | Krahasimet dokumentojnë punën e kursyer, kohën dhe efektin në cilësi për krasitjen dhe riparimin selektiv. |
| K18 | SMALL përfundoi brenda kufijve. MEDIUM, LARGE dhe EXTREME arritën afatin në të dyja provat. Kërkesa mbetet e hapur për këto profile. |
