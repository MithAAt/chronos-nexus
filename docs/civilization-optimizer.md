# Integrimi i sistemit Chronos Nexus

`CivilizationOptimizer.optimize(Scenario)` nis një sesion. Skenari i ripërdorshëm përmban grafin, flotën, misionet, inventarët, projektet, buxhetin, pyetjet diagnostikuese të rrugëve, horizontin, seed-in dhe koeficientët e vlerësimit. `Session.current()` jep planin, ndërsa `Session.apply(Event)` kthen planin e përditësuar dhe statistikat e riparimit.

## Rrjedha dhe kufizimet

1. `InfrastructureOptimizer` rekomandon projektet brenda buxhetit me 0/1 Knapsack. Rekomandimet llogariten në fillim të sesionit dhe nuk zbatohen në galaktikë.
2. `PreventiveSupplyPlanner` përdor `ResourceAllocator` dhe `StockForecaster` për mungesat dhe propozimet Min-Cost Flow. Propozimet dhe misionet e kërkuara hyjnë në një thirrje të vetme të `MissionScheduler`, me të njëjtat gjendje flote, rezervime të rrugëve dhe inventarëve. Vetëm caktimet e pranuara bëjnë rezervime. Një mision i zakonshëm pranohet deri në orën e afatit. Një furnizim parandalues duhet të mbërrijë para shterimit.
3. `PlanInvalidationDetector` verifikon planin e kombinuar. Pyetjet `RouteQuery` raportojnë Dijkstra sipas distancës dhe peshave. Këto rrugë diagnostikuese nuk zëvendësojnë itinerarin e planifikuar. Kjo shmang caktimin e rrugëve pa kontroll të flotës, karburantit dhe rezervimeve.
4. `MonteCarloSimulator` vlerëson segmentet e mbetura të caktimeve. Kur një segment nuk ka përfunduar ende, përdoret e gjithë koha e tij si kufi konservativ. Vlerësimet janë margjinale për secilin mision, me të njëjtin seed të konfigurueshëm. Dështimi ose vonesa e një misioni në simulim nuk përhapet te misioni pasues i asaj anijeje.
5. `IncrementalReplanner` zbaton ngjarjen përmes `EventProcessor`, ruan rezervimet e vlefshme dhe riparon caktimet e prekura. Fillimi i një misioni të ri me ngarkesë kërkon lidhje të inventarëve në skenarin hyrës. Një kërkesë e tillë gjatë sesionit refuzohet derisa të ofrohet një API për lidhjen e inventarëve. Riparimi ripërdor propozimet e alokimit fillestar dhe nuk gjeneron alokim të ri pas çdo ngjarjeje.

Planet nuk ekzekutojnë ngarkime, dërgesa ose ndërtime. Numri i misioneve të përfunduara ose të dështuara vjen nga statuset e vëzhguara. Mungesa e projektuar merr parasysh vetëm lëvizjet e caktuara brenda horizontit nga vëzhgimi përkatës i stokut. Ajo është një bilanc i njësive me hyrjet e daljet e planifikuara dhe mund të ndryshojë me ardhjen e matjeve të reja. Nuk mat kohëzgjatjen e ndërprerjeve të stokut. Realizueshmëria e ngarkimeve dhe e magazinimit kontrollohet në orët e planit nga regjistri i rezervimeve.

## Funksioni i vlerësimit

`CivilizationScore` merr koeficientë jonegativë për 12 termat. Termat që mungojnë kanë peshë zero. Vlerësimi është shuma e gjashtë përfitimeve të peshuara minus shuma e gjashtë penaliteteve të peshuara. Ky është vlerësim i planit të prodhuar dhe jo një objektiv i optimizuar globalisht. Vlerat standarde përdorin peshë 4 për mbulimin kritik, 5 për suksesin dhe dështimin, 1 për termat e tjerë dhe 0 për kohën e llogaritjes, që rezultati standard të riprodhohet. Peshat shprehin pikë për njësi dhe duhen kalibruar kur ndryshon skenari.

| Termi | Matja e përdorur |
| --- | --- |
| Mbijetesa | Njësi të mbuluara të ushqimit, ujit dhe barnave. Është tregues i furnizimit kritik, pa model demografik. |
| Siguria e burimeve | Njësi të mungesës së projektuar që mbulohen nga caktimet. |
| Rritja ekonomike | Përfitimi strategjik i investimeve të rekomanduara, përjashtuar stacionet kërkimore. |
| Progresi shkencor | Përfitimi i stacioneve kërkimore të rekomanduara. |
| Zgjerimi | Numri i vendndodhjeve të ndryshme me investim të propozuar. |
| Suksesi i misioneve | Shuma e probabiliteteve të simuluara të mbërritjes në afat për misionet aktive ose të planifikuara. |
| Kostoja e transportit | Orët e planifikuara të fluturimit, përfshirë pozicionimin, shumëzuar me tarifën orare. |
| Humbja e burimeve | Teprica e parashikuar mbi kapacitetin pa ndërhyrje. |
| Dështimet | Dështimet e vëzhguara plus shuma e probabiliteteve të dështimit të fluturimeve të planifikuara. |
| Risku | Shuma e riskut të deklaruar të segmenteve të mbetura. |
| Energjia | Karburanti i planifikuar si tregues i konsumit energjetik. |
| Kostoja llogaritëse | Milisekondat e matura për planifikimin ose përditësimin deri te llogaritja e rezultatit. |

Raporti përfshin edhe numrin e caktimeve të realizueshme, shumën e prioriteteve, mungesat e pambuluara dhe koston e buxhetin e investimeve veçmas nga rezultati.

## Kompleksiteti dhe prova

Kostoja e integrimit është shuma e kostove të [alokimit](resource-allocation.md), [Greedy-t](mission-scheduling.md), [Knapsack-ut](infrastructure-optimization.md) dhe validimit. Për Q pyetje rrugësh shtohen 2Q kërkime Dijkstra. Për N prova dhe L segmente të mbetura në gjithë orarin, simulimet kushtojnë më së shumti O(NL). Përpunimi i rezultateve skanon misionet, segmentet, inventarët dhe investimet, me renditje O(I log I) për I inventarë. Hapësira përmbledh gjendjen e grafit, planin dhe hapësirën e punës së komponentit aktiv. Për përditësime përdoret [riparimi inkremental](incremental-replanning.md), pastaj kontrolli i planit dhe raportimi.

`CivilizationDemo.scenario()` është shembull i konfigurimit; benchmark-et mund t'i kalojnë optimizuesit skenarë të gjeneruar dhe të lexojnë `Plan.elapsedNanos()` dhe statistikat e riparimit. Ekzekutimi i shembullit me JDK 21 dha:

| Gjendja | Misione të realizueshme | Prioriteti | Mungesa e pambuluar | Suksesi i furnizimit | Kosto operative | Risku |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Para bllokimit | 2 | 1001 | 0 | 80.94% | 4 | 0.20 |
| Pas bllokimit | 2 | 1001 | 0 | 95.70% | 10 | 0.04 |

Furnizimi kalon nga rruga 1 te segmentet 2 dhe 3. Mbërritja e planifikuar kalon nga ora 5 në 8, misioni i pavarur ripërdoret dhe investimi i propozuar mbetet një fermë me kosto 4 dhe buxhet të mbetur 1. Të dy raportet kanë zero përfundime të vëzhguara. Testet integruese kontrollojnë edhe garën për stok e kapacitet, mungesën pa flotë, konfigurimin e rezultatit dhe skenarin bosh. Matjet në shkallë mbeten jashtë kësaj faze.

```powershell
mvn clean test
java -cp target/classes chronosnexus.CivilizationDemo
```
