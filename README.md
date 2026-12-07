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

- Problemi, arkitektura, CivilizationScore, pseudokodi, korrektësia dhe kompleksiteti. [Raporti teknik](#raporti-teknik-përfundimtar)
- Kërkesat origjinale, kriteret e pranimit, Java, testet, matjet dhe kufizimet. [Matrica K1–K18](docs/requirements-audit.md)
- Komandat, shembujt numerikë, K14 dhe pyetjet e mbrojtjes. [Udhëzuesi](docs/defense-guide.md)
- Historiku i fazave dhe checklist-a. [Roadmap](docs/ROADMAP.md)

## Matjet dhe kufijtë

SMALL e përfundoi ciklin me pesë ngjarje brenda buxhetit lokal. MEDIUM, LARGE dhe EXTREME arritën timeout në provat e shkallëzimit. Cache-i i planifikuesit mbetet i çaktivizuar si parazgjedhje. K1 dhe K16 mbeten të pjesshme në shkallë të madhe, K18 është verifikuar vetëm për SMALL dhe K14 paraqitet si kandidat për mbrojtje personale. [Matjet bazë](docs/performance-results.md) · [Fluksi](docs/min-cost-flow-optimization.md) · [Cache-i](docs/mission-scheduler-optimization.md) · [CSV-të](docs/results/)

Për një provë SMALL pas testeve, përdor një shteg të ri për CSV-në. Arkivi i krijuar me `git archive` shënon commit-in burimor në [SUBMISSION-REVISION.txt](SUBMISSION-REVISION.txt).

```powershell
if (Test-Path -LiteralPath .git) {
    $revision = git rev-parse HEAD
} else {
    $revision = (Get-Content -LiteralPath SUBMISSION-REVISION.txt -Raw).Trim()
}
if ($revision -notmatch '^[0-9a-f]{40}$') { throw 'Missing or invalid source commit ID.' }
java -cp target/classes chronosnexus.DatasetBenchmark SMALL 2026 64 $revision target/submission-small.csv
```

## Raporti teknik përfundimtar

### Problemi dhe objektivat

Chronos Nexus koordinon furnizimin, flotën, misionet dhe investimet në një galaktikë që ndryshon gjatë simulimit. Vendimet konkurrojnë për stok, kohë, karburant, kapacitet transporti dhe buxhet. Sistemi e ndan problemin në nënprobleme, përdor metoda ekzakte kur modeli e lejon dhe heuristika për orarin dhe riparimin. Optimumi i secilit nënproblem nuk garanton optimum për sistemin e integruar.

### Grafi dhe entitetet

Galaktika është multigraf i orientuar G=(V,E). Çdo skaj është (id, u, v) me distancë, kohë të pritshme dhe kufij të kohës, karburant, rrezik, kapacitet, probabilitet dështimi dhe gjendje hapur/mbyllur. Paralelet kanë ID të pavarura. Grafin e hapur e përbëjnë skajet aktualisht të disponueshme. Listat e fqinjësisë dhe indeksi sipas ID-së përdorin O(V+E) hapësirë. Shtimi është mesatarisht O(1) i amortizuar dhe ndryshimi sipas ID-së mesatarisht O(1). Nyjet identifikohen nga emri i lokacionit.

| Entiteti | Përfaqësimi dhe marrëdhëniet |
| --- | --- |
| Planet | Nyje me popullsi, pozicion, nivel teknologjie, mbrojtje, rëndësi dhe inventarë. |
| Colony | Koloni me lokacion në graf, popullsi dhe inventar të vet. |
| SpaceStation | Stacion në një lokacion të regjistruar, me inventar të vet dhe kapacitete magazinimi sipas burimit. |
| Spacecraft | Anije në lokacion, me shpejtësi, ngarkesë, karburant, besueshmëri, kosto dhe orë gatishmërie. |
| ResourceType / ResourceInventory | Lloji i burimit dhe stoku, kapaciteti, prodhimi, konsumi dhe rëndësia për secilin pronar. |
| Route | Skaj i orientuar mes lokacioneve, me peshat dhe gjendjen e mësipërme. |
| Mission | Punë me origjinë, destinacion, ngarkesë, afat, prioritet, kërkesa të anijes dhe status. |
| Event | Identitet, orë dhe ndryshim i tipizuar që prek modelin ose orarin. |

[Entitetet dhe validimet](docs/resource-model.md) · [Misionet dhe ngjarjet](docs/mission-model.md)

### Arkitektura

```mermaid
flowchart TD
    A["Skenari: graf, flotë, misione, inventarë"] --> B["CivilizationOptimizer.Session"]
    B --> C["StockForecaster + ResourceAllocator"]
    C --> D["PreventiveSupplyPlanner + MissionScheduler"]
    B --> D
    B --> E["InfrastructureOptimizer"]
    B --> F["RoutePlanner: pyetje diagnostikuese"]
    D --> G["PlanInvalidationDetector"]
    G --> H["MonteCarloSimulator + CivilizationScore"]
    E --> H
    F --> H
    H --> I["Plani dhe metrikat"]
```

```mermaid
flowchart LR
    A["Ngjarja"] --> B["EventProcessor"]
    B --> C["Indeksi i varësive dhe validimi"]
    C --> D["Riparimi selektiv"]
    D --> E{"Plan i vlefshëm, pa humbje të misionit të ardhshëm?"}
    E -->|Po| G["Plani dhe indeksi i përditësuar"]
    E -->|Jo| F["Planifikimi i plotë i punëve të ardhshme"]
    F --> G
```

Propozimet parandaluese dhe misionet e kërkuara ndajnë të njëjtat rezervime. Planet nuk kryejnë dërgesa apo ndërtime fizike. Sesioni ruan propozimet e alokimit fillestar gjatë riparimit. Pyetjet diagnostikuese të rrugës dhe krahasimi i politikave nën pasiguri nuk mbishkruajnë orarin operacional. [Kontrata e integrimit](docs/civilization-optimizer.md)

### CivilizationScore

S = Σ wᵢxᵢ për përfitimet − Σ wⱼxⱼ për penalitetet. Peshat janë jonegative dhe të konfigurueshme. Një term i munguar ka peshë zero.

| Termi | Shenja | Pesha standarde | Matja |
| --- | --- | ---: | --- |
| Mbijetesa | + | 4 | Njësitë e mbuluara të ushqimit, ujit dhe barnave |
| Siguria e burimeve | + | 1 | Njësitë e mbuluara të mungesës së projektuar |
| Rritja ekonomike | + | 1 | Përfitimi i investimeve, përveç kërkimit |
| Progresi shkencor | + | 1 | Përfitimi i stacioneve kërkimore |
| Zgjerimi territorial | + | 1 | Lokacione me investime të rekomanduara |
| Suksesi i misioneve | + | 5 | Shuma e probabiliteteve për mbërritje në afat |
| Kostoja e transportit | − | 1 | Orët operative shumëzuar me tarifën orare |
| Humbja e burimeve | − | 1 | Teprica mbi hapësirën e magazinimit pa ndërhyrje |
| Dështimet | − | 5 | Dështimet e vëzhguara plus probabilitetet e dështimit të planeve |
| Risku | − | 1 | Shuma e riskut të segmenteve të mbetura |
| Energjia | − | 1 | Karburanti i planifikuar |
| Kostoja llogaritëse | − | 0 | Milisekondat e matura deri te llogaritja e rezultatit |

Njësitë dhe shkallët ndryshojnë. Peshat janë ilustruese, ndërsa mbijetesa dhe zgjerimi janë tregues të tërthortë. Kostoja llogaritëse mbetet e matshme me peshë standarde zero për riprodhueshmëri. Pikët vlerësojnë planin dhe raportohen krahas mungesave, misioneve dhe kostos. Në SMALL pikët u rritën pas ngjarjeve edhe pse misionet e realizueshme ranë.

### Algoritmet

#### Dijkstra dhe rutimi shumëobjektiv

```text
distance[source] = 0; push source in min-priority queue
while queue has an entry:
    remove minimum; skip stale labels
    if destination was settled: reconstruct route by predecessor edge IDs
    for each available outgoing edge that passes live filters:
        relax destination with the selected additive edge cost
return unreachable
```

Distanca përdor pesha jonegative. Për rutimin e peshuar, c = w_d·distancë + w_f·karburant + w_t·kohë + w_r·risk + w_b·(−log(1−p)). Termi i fundit e kthen produktin e probabiliteteve të mbijetesës në shumë. Kur w_b është pozitiv, p=1 përjashtohet. Me pesha jonegative, etiketa e nxjerrë me minimum nuk mund të ulet nga një rrugë që kalon më vonë në një skaj tjetër. Rezultati është optimum për koston e zgjedhur. Pesha e vetme e agreguar nuk përshkruan të gjithë frontin Pareto.

Me hyrje të vonuara në radhë, koha deri O(V+E log(E+1)) dhe hapësira O(V+E). Destinacioni i barabartë me origjinën përfundon pas etiketës së parë. Në praktikë puna varet nga pjesa e grafit e vendosur para destinacionit. [Rutimi dhe verifikimi](docs/route-planning.md)

#### Parashikimi dhe Minimum-Cost Flow

```text
project stock = current stock + days × (production − consumption)
derive dispatchable stock, shortage, and depletion hour
for each resource in declared order:
    build residual graph with a super-source and a super-sink
    initialize potentials, using Bellman–Ford for active negative costs
    while Dijkstra on reduced costs reaches the sink:
        update capped potentials; augment by bottleneck capacity
    decompose flow into forward shipments; debit shared route budgets
```

Fluksi maksimizohet së pari. Mes flukseve maksimale minimizohet çifti ekzakt (penalitet prioriteti, kosto transporti). Harqet e kundërta lejojnë rishpërndarje me ruajtje sasie. Me c′(u,v)=c(u,v)+p(u)−p(v), rendi i shtigjeve me të njëjtat skaje ruhet dhe peshat reziduale të arritshme janë jonegative. Një augmentim minimal ruan optimumin për sasinë e arritur. Mungesa e shtegut provon fluks maksimal. Buxheti ndahet në rend burimesh, ndaj garancia vlen për një burim me kapacitetet e mbetura.

Për N nyje, A harqe dhe I augmentime, kostoja e prodhimit është deri O((I+1)(N+A log(A+1))). Inicializimi i përgjithshëm me kosto negative shton deri O(N(N+A)). Zbërthimi kushton deri O(A(N+A)); hapësira e punës është O(N+A). Pa furnizim ose kërkesë, kërkimi kapërcehet. Numri i augmentimeve varet nga rrjeti dhe sasitë. [Parashikimi dhe alokimi](docs/resource-allocation.md) · [Potencialet dhe testet](docs/min-cost-flow-optimization.md)

#### Greedy për misionet

```text
sort mission jobs by descending priority, ascending deadline, importance and ID
for each pending job:
    for each eligible ship:
        find fastest and lowest-fuel repositioning and delivery candidates
        check ship, route, deadline and stock constraints
    accept the feasible candidate with earliest arrival, then fuel and ID
    commit projected ship state and reservations, or report rejection
```

Përparësia e rëndësisë është zbritëse dhe ajo e ID-së rritëse. Gjendja e anijes, buxheti i skajeve dhe regjistri i stokut përditësohen vetëm për një caktim të pranuar. Induksioni mbi caktimet ruan realizueshmërinë e këtij modeli. Zgjedhja lokale mund të humbë një kombinim më të mirë ose një moment nisjeje të ndërmjetëm.

Me M misione, S anije dhe B punë inventari për kandidat, koha është O(M log M + MS(V+E log(E+1)+B)). Hapësira është O(M+S+V+E), plus segmentet e pranuara dhe të dhënat e rezervimeve. Rasti i lehtë kapërcen kërkimet kur s’ka anije të përshtatshme. [Planifikimi dhe kufizimet](docs/mission-scheduling.md)

#### Programimi dinamik 0/1 Knapsack

```text
frontier = {cost 0: benefit 0}
for each candidate:
    merge previous states with states obtained by adding this candidate once
    omit over-budget states and prune states dominated by cheaper ones
select maximum benefit, breaking ties by lower cost
reconstruct the selected investments through predecessor links
```

Përsëritja V(i,b)=max(V(i−1,b), vᵢ+V(i−1,b−cᵢ)) ndan rastet pa dhe me kandidatin; rasti i dytë lejohet kur cᵢ≤b. Tabela e rrallë mban gjendje sipas kostos. Gjendja me përfitim jo më të madh dhe kosto më të lartë nuk ndihmon në vijim për përfitime aditive dhe kandidatë të pavarur. Nëse të gjithë kandidatët e dobishëm hyjnë në buxhet, përdoret rruga e shpejtë.

Për n kandidatë, F gjendje të mbajtura dhe T lidhje rindërtimi përdoret deri O(nF log(F+1)) kohë plus përgatitja dhe O(n+F+T) hapësirë. F varet nga buxheti integral, ndaj kufiri është pseudopolinomial. Kufiri i gjendjeve nuk kthen një optimum të supozuar kur tejkalohet. [Knapsack dhe enumerimi](docs/infrastructure-optimization.md)

#### Riparimi inkremental

```text
apply event; look up direct dependencies in the reverse index
validate reservations; propagate invalidity to same-ship successors
keep mandatory and still-valid assignments; seed their reservations
schedule pending work; validate the merged plan
if invalid or a formerly scheduled future mission is lost:
    release optional reservations and replan all future jobs
rebuild the dependency index
```

Harta lidh rrugët, anijet, misionet dhe inventarët me caktimet. Përhapja pengon ruajtjen e një misioni që varet nga një pozicion, orë ose karburant i pavlefshëm. Validimi dhe regjistrat e njëjtë përdoren edhe në bazën e plotë. Riparimi ruan realizueshmërinë e kontrolluar, por ruajtja e një rruge të vlefshme mund të ketë kosto më të lartë.

Me M caktime dhe L segmente, indeksi kërkon O(M+L) kohë të pritshme dhe hapësirë. Përhapja kushton O(a+eₐ) mbi caktimet dhe lidhjet e prekura. Validimi ende skanon orarin dhe riprodhimi i inventarëve të përbashkët mund të arrijë O(M²). Puna Greedy varet nga q punët e liruara ose të pambuluara. Në rastin lokal q mund të jetë zero. Në rastin e keq ndiqet edhe nga një thirrje e plotë. Hapësira shtesë përfshin graf, indeks, rezervime dhe plan. [Riparimi dhe kontributi kandidat](docs/incremental-replanning.md)

#### Monte Carlo

```text
validate itinerary and compute analytical survival as product of (1 − failure probability)
repeat N times with seeded RNG:
    for each remaining segment:
        draw independent success and a bounded travel time
        apply the speed-imposed minimum
        stop the trial on failure
    update success, on-time, and travel statistics for completed trials
```

Shpërndarja e kohës është e kufizuar dhe përshtatet me pikën e pritshme në interval; koha efektive respekton kufirin nga shpejtësia. Për pavarësi, produkti i mbijetesave jep referencë analitike për suksesin. Përqindja në afat përdor të gjitha provat. Statistikat e kohës kushtëzohen te provat e suksesshme. Pavarësia e segmenteve dhe vlerësimi margjinal i misioneve nuk modelojnë dështime të ndërlidhura mes fluturimeve.

Për N prova dhe L segmente koha është deri O(NL), hapësira O(L), me statistika të rrjedhës. Segmenti i bllokuar ose me dështim të sigurt përfundon pas kontrollit paraprak. Puna e pritshme varet nga shansi për të arritur çdo segment. [Modeli dhe krahasimet](docs/uncertainty-simulation.md)

#### Reduktimi i punës

PriorityQueue shmang skanimin linear të nyjeve, Dijkstra rezidual përfundon te fundi, Knapsack krasit gjendjet e dominuara dhe riparimi selektiv ruan vendime të vlefshme. Cache-i eksperimental ruan kohëzgjatjen BigDecimal sipas objektit të pandryshueshëm Route dhe shpejtësisë. Tabela ka 16 384 vende për planifikim, me O(1) kërkim dhe O(C) hapësirë. Disponueshmëria dhe rezervimet kontrollohen nga gjendja aktuale. Cache-i mbetet **i çaktivizuar si parazgjedhje**. [Eksperimenti me cache](docs/mission-scheduler-optimization.md)

Rastet mesatare teorike kërkojnë një shpërndarje hyrjesh. Medianat më poshtë matin skenarët e ekzekutuar. Kostoja e operacioneve ekzakte varet edhe nga gjatësia e numrave.

### Eksperimentet

Matjet përdorën JDK 21.0.10, Windows x64, Intel i5-7300U, seed 2026, 64 prova Monte Carlo për mision dhe pesë ngjarje. JVM-të e veçuara përdorën Serial GC dhe dy procesorë të deklaruar. Një warmup SMALL dhe dy prova të matura për profil ose variant u kryen në seri. Provat me timeout nuk japin kohë ose cilësi të fazave të papërfunduara. Heap-i është maksimum i kampionuar, jo kulmi i working set-it.

| Profili | Planetë / rrugë / misione | Kufiri s / heap MiB | PR #17, status | PR #18, status | PR #19, status |
| --- | --- | --- | --- | --- | --- |
| SMALL | 100 / 500 / 50 | 60 / 512 | 2/2 OK | 2/2 OK | 4/4 OK |
| MEDIUM | 1 000 / 10 000 / 500 | 120 / 768 | 2/2 timeout në ngjarje | 2/2 timeout në ngjarje | 4/4 timeout. 2 pa cache në planin fillestar, 2 me cache në ngjarje |
| LARGE | 10 000 / 100 000 / 5 000 | 180 / 1 024 | 2/2 timeout në planin fillestar | 2/2 timeout në planin fillestar | Pa përsëritje |
| EXTREME | 100 000 / 1 000 000 / 50 000 | 240 / 2 048 | 2/2 timeout në planin fillestar | 2/2 timeout në planin fillestar | Pa përsëritje |

| Krahasimi | Matja reale | Interpretimi |
| --- | --- | --- |
| Dijkstra PQ / skanim | SMALL 1,071 / 0,712 ms; MEDIUM 20,004 / 31,547 ms | Distanca e njëjtë. Përparësia ndryshon sipas madhësisë. |
| Fluksi para / pas | 6 494 / 5 079 relaksime në 200 grafe, 203 augmentime secili | I njëjti fluks dhe kosto. Provat e plota nuk provuan përshpejtim. |
| Knapsack pa / me krasitje | 416 / 231 kalime, përfitim 184 me kosto 39 | Mediana e kohës u rrit nga 0,779 në 1,089 ms. |
| Riplanifikim lokal selektiv / i plotë | 2 / 3 rillogaritje, cilësi e njëjtë | Kur aktivizohet fallback, përpjekja selektive shton punë. |
| SMALL pa / me cache | 1,152 / 1,122 s punë JVM; 1,426 / 1,438 s proces; 67,8 / 66,9 MiB heap | 288 570 llogaritje të shmangura dhe cilësi e njëjtë. |
| MEDIUM me cache | 106,048 s plan fillestar median; 78,7 MiB heap i kampionuar | Varianti pa cache u ndërpre përpara përfundimit të planit në provat e çiftuara. |

K1 dhe K16 mbeten të pjesshme për shkallë të madhe. K18 është verifikuar për SMALL me buxhetet lokale. Rezultatet për profilet e tjera dhe buxhetet zyrtare të vlerësimit mbeten të hapura. K14 mbetet kandidat që studenti duhet të argumentojë personalisht. [Auditimi](docs/requirements-audit.md) · [Matjet bazë](docs/performance-results.md) · [Fluksi](docs/min-cost-flow-optimization.md) · [Cache-i](docs/mission-scheduler-optimization.md) · [CSV-të](docs/results/)

### Përfundimet

Integrimi tregon se metodat ekzakte të rutimit, fluksit dhe përzgjedhjes së investimeve mund të punojnë së bashku me një orar heuristik dhe riparim selektiv. Matjet tregojnë më pak relaksime në korpusin e fluksit dhe më pak kalime me krasitjen e Knapsack. Vetëm SMALL përfundoi ciklin e plotë brenda buxhetit të paracaktuar. Kjo kufizon pretendimet për shkallëzimin dhe e mban cache-in eksperimental të çaktivizuar si parazgjedhje.
