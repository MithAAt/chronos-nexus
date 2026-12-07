# Chronos Nexus

Projekt individual për lëndën Dizajni dhe Analiza e Algoritmeve. Programi ekzekutohet në konsolë me Java 21.

## Versioni i parë

Programi krijon një graf me 5 planetë dhe 7 rrugë të orientuara. Çdo planet ka një listë me rrugët që dalin prej tij. Një rresht si `Aster -> Borealis (4)` tregon një rrugë nga Aster në Borealis me distancë 4 njësi. Elara shfaqet me listë bosh, sepse në shembull ka vetëm rrugë që hyjnë në të.

`GalaxyGraph` përdor një `LinkedHashMap` që lidh çdo planet me listën e rrugëve dalëse dhe ruan rendin e shtimit të planetëve. `Planet` dhe `Route` janë tipe `record`, ndaj Java krijon metodat e leximit si `name()` dhe `distance()`.


## Modeli dinamik i rrugëve

Grafi është i orientuar dhe i peshuar (K1). `Planet` dhe `Route` mbulojnë pjesën e K2 që përdor kjo fazë. Kolonitë, stacionet, anijet, burimet, misionet dhe ngjarjet i përkasin fazave të mëvonshme.

| Atributi | Tipi, njësia dhe validimi |
| --- | --- |
| Burimi dhe destinacioni | `Planet` me referenca që nuk mund të jenë null. Lejohen rrugë nga një planet te vetja. |
| `distance` | `int` jonegativ, në njësi distance të modelit. |
| `travelTimeHours`, `minTravelTimeHours`, `maxTravelTimeHours` | `double` të fundëm, në orë, me `0 ≤ minimumi ≤ koha e pritshme ≤ maksimumi`. |
| `fuelCost` | `double` i fundëm dhe jonegativ, në njësi karburanti për një përshkim. |
| `risk` | `double` nga 0 në 1, tregues i normalizuar i rrezikut. |
| `maximumCapacity` | `int` jonegativ, në njësi ngarkese për një përshkim. |
| `failureProbability` | `double` nga 0 në 1, probabiliteti i dështimit për një përshkim. |
| `available` | `boolean` që tregon nëse rruga është e hapur tani. |

Brezat e kohës dhe probabiliteti ruajnë të dhënat bazë të pasigurisë (K12). Konstruktori `Route(source, destination, distance)` përdor zero për metrikat e reja dhe `true` për disponueshmërinë. Këto zero janë vlera për kompatibilitet. Shtatë rrugët e demos ruajnë distancat origjinale dhe kanë metrika të tjera sintetike për ilustrim.

`addRoute` kthen një ID `long` unike brenda grafit për çdo shtim, edhe për dy rrugë me të njëjtat atribute. ID-të mund të lexohen edhe nga `getOutgoingIdentifiedRoutes(planet)`. Përdor `setRouteAvailability(id, false)` për bllokim ose `setRouteAvailability(id, true)` për riaktivizim (K8). `getRoute(id)` kthen vlerën aktuale. Të dyja metodat refuzojnë ID të panjohura. Rrugët e bllokuara mbeten në listat dalëse dhe dallohen nga `available()`. Pamja e listës përditësohet, ndërsa një objekt `Route` i lexuar më herët ruan vlerën që kishte në atë moment.

`LinkedHashMap` ruan rendin e planetëve dhe `ArrayList` rendin e rrugëve dalëse. Një `HashMap` lidh çdo ID me listën dhe indeksin e rrugës. Kërkimi dhe ndryshimi i disponueshmërisë marrin kohë mesatare O(1). Shtimi kushton mesatarisht O(1) të amortizuar dhe kalimi nëpër daljet e një planeti kushton O(d), ku d është numri i rrugëve dalëse. Hapësira është O(V + E) për V planetë dhe E rrugë. ID-të janë lokale në memorie dhe modeli përdoret nga një rrjedhë ekzekutimi. Kjo fazë ruan pasigurinë dhe përditëson gjendjen e rrugëve. Riplanifikimi, simulimi dhe vlerësimi në shkallë të madhe mbeten për fazat e ardhshme.

## Ekzekutimi në IntelliJ IDEA

1. Zgjidh **File → Open** dhe hap dosjen e projektit që përmban `pom.xml`, ose hap vetë `pom.xml` si projekt.
2. Te **File → Project Structure → Project**, cakto **Project SDK** në JDK 21.
3. Hap `src/main/java/chronosnexus/Main.java` dhe kliko trekëndëshin e gjelbër pranë metodës `main`. Zgjidh **Run 'Main.main()'**.
4. Në panelin **Run**, kontrollo pesë rreshtat me emrat e planetëve dhe shtatë rreshtat me shigjetën `->`.

## Planifikimi i misioneve dhe furnizimi parandalues

`MissionScheduler` përdor Greedy për të caktuar anijet sipas prioritetit dhe afatit. `PreventiveSupplyPlanner` kthen mungesat e parashikuara në misione kandidate dhe verifikon stokun, kohën dhe kapacitetin e mbërritjes. Për provat e K6 dhe K11, ekzekuto `mvn -Dtest=MissionSchedulerTest,PreventiveSupplyPlannerTest test`. [Pseudokodi, analiza dhe rezultatet](docs/mission-scheduling.md) dokumentojnë gjithashtu teknikën e tretë për K13 dhe kompleksitetin për K15.


## Përzgjedhja e infrastrukturës

`InfrastructureOptimizer` rekomandon investime me përfitimin më të madh brenda buxhetit me programim dinamik 0/1 Knapsack. Ai ruan kombinimet sipas kostove të arritshme dhe kufizon numrin e gjendjeve të krijuara. Testi i K7 krahason rezultatin me Greedy dhe me enumerim të plotë. [Modeli, formula, rindërtimi dhe kompleksiteti](docs/infrastructure-optimization.md) dokumentojnë K7 dhe teknikën e katërt për K13, me analizë për K15.

## Ngjarjet dinamike dhe vendimet e prekura

`EventProcessor` përpunon ngjarjet në rend kronologjik, ndërsa `PlanInvalidationDetector` kontrollon një orar ekzistues pas ndryshimit. Rezultati dallon një caktim të pavlefshëm nga një caktim i realizueshëm që meriton rishikim. [Modeli, algoritmi dhe testet për K8–K9](docs/event-processing.md)

## Riplanifikimi inkremental

`IncrementalReplanner` përdor varësitë e ngjarjeve për të ruajtur caktimet e vlefshme dhe për të riparuar misionet e prekura. Nëse riparimi lokal humbet një mision të planifikuar, provon riplanifikimin e plotë me të njëjtat kufizime. [Shembulli për mbrojtje, algoritmi dhe krahasimet K10/K14](docs/incremental-replanning.md)

## Vendimmarrja nën pasiguri

`MonteCarloSimulator` vlerëson kohën dhe dështimin e segmenteve me seed të konfigurueshëm. `MissionUncertaintyPlanner` krahason zgjedhjet sipas kohës nominale dhe probabilitetit të mbërritjes në afat. [Modeli, testet dhe rezultatet për K12](docs/uncertainty-simulation.md)

## Demoja e integruar

Ekzekuto `chronosnexus.CivilizationDemo` në IntelliJ ose përdor `java -cp target/classes chronosnexus.CivilizationDemo` pas `mvn clean test`. Demoja tregon planin para dhe pas bllokimit të një rruge, rezervimet, investimet e propozuara dhe rezultatet e Monte Carlo. [Arkitektura dhe funksioni i vlerësimit](docs/civilization-optimizer.md)

## Dataset-et dhe benchmark-u

`DatasetGenerator` riprodhon katër profilet akademike nga një seed. Pas kompilimit, `DatasetBenchmark` mund të ekzekutojë një profil në një JVM me afat dhe heap të kufizuar dhe të shkruajë CSV. [Gjeneratori dhe buxhetet fillestare](docs/dataset-benchmark.md). [Matjet bazë dhe CSV-të](docs/performance-results.md). [Optimizimi i fluksit dhe krahasimi para/pas](docs/min-cost-flow-optimization.md). [Provat e cache-it të planifikuesit](docs/mission-scheduler-optimization.md)

## Fazat e ardhshme

Plani i mëposhtëm përmbledh fazat pas modelit dinamik të rrugëve.

| Faza | Çfarë ndërtohet | Si verifikohet |
| --- | --- | --- |
| Algoritmet | Zbatohen algoritmet e kërkuara nga detyra, një nga një, mbi grafin e galaktikës. | Krahasoj rezultatet me llogaritje me dorë në grafe të vogla dhe provoj raste me destinacion të paarritshëm kur algoritmi punon me rrugë. |
| Kontributi individual | Përcaktoj dhe zbatoj kontributin tim individual sipas kërkesës zyrtare dhe dokumentoj vendimet e zbatimit. | Përgatis një skenar demonstrimi me hyrje dhe rezultat të pritshëm që mund ta riprodhoj dhe ta shpjegoj. |
| Simulimi | Ndërtoj një simulim që zbaton ngjarjet sipas një skenari dhe shfaq gjendjen pas çdo hapi. | Ndjek me dorë një skenar të shkurtër dhe krahasoj rendin e ngjarjeve dhe gjendjen pas secilës me daljen e programit. |
| Riplanifikimi | Përditësoj planin kur ndryshon një rrugë, për shembull kur bëhet e pakalueshme. | Provoj një rast me rrugë alternative dhe një rast ku destinacioni bëhet i paarritshëm. |
| Eksperimentet | Përgatis grafe me madhësi dhe dendësi të ndryshme dhe regjistroj hyrjet, rezultatet dhe kohët. | Përsëris matjet me të njëjtat hyrje dhe të njëjtin konfigurim dhe kontrolloj sa ndryshojnë kohët mes përsëritjeve. |
| Analiza e kompleksitetit | Arsyetoj kohën dhe hapësirën e nevojshme në varësi të numrit të planetëve V dhe rrugëve E. | Kontrolloj analizën kundrejt operacioneve në kod dhe krahasoj prirjen teorike me matjet për madhësi të ndryshme. |
