# Udhëzues për demonstrim dhe mbrojtje

## Përgatitja në IntelliJ IDEA

1. Hap **File → Open** dhe zgjidh dosjen e projektit me `pom.xml`. Ngarko modelin Maven kur IntelliJ ta kërkojë.
2. Te **File → Project Structure → Project** cakto JDK 21. Te **Settings → Build Tools → Maven → Runner** zgjidh JDK 21 edhe për Maven. Kontrollo versionin në terminal me `mvn -version`.
3. Në panelin Maven, hap **Lifecycle → test** ose përdor komandat më poshtë. Kontrollo numrin e testeve dhe vlerat zero për failures, errors dhe skipped.
4. Hap [Main.java](../src/main/java/chronosnexus/Main.java) dhe ekzekuto `main` nga shigjeta pranë metodës. Vepro njësoj për [CivilizationDemo.java](../src/main/java/chronosnexus/CivilizationDemo.java).
5. Mbaj të hapura `MissionScheduler.java`, `IncrementalReplanner.java` dhe raportin. Pas demos, trego një herë rrjedhën e kodit dhe një test që provon sjelljen.

Nga PowerShell në rrënjën e projektit, me JDK 21 dhe Maven në PATH:

```powershell
java -version
mvn -version
mvn clean test
java -cp target/classes chronosnexus.Main
java -cp target/classes chronosnexus.CivilizationDemo
mvn "-Dtest=IncrementalReplannerTest,MinimumCostFlowTest,InfrastructureOptimizerTest" test
```

## Rendi i demonstrimit

**Main.** Numëro 5 planetë dhe 7 shigjeta të orientuara. Trego `Aster -> Borealis (4)`, pastaj Elara që s’ka rrugë dalëse. Te `GalaxyGraph`, listat e fqinjësisë mbajnë skajet dhe ID-ja identifikon skajin paralel që ndryshon.

**CivilizationDemo.** Para mbylljes, `alpha` furnizon përmes rrugës 1, niset në orën 4 dhe mbërrin në orën 5. Pas mbylljes në orën 1, përdor rrugët 2 dhe 3, me mbërritje në orën 8. Misioni `survey` i `beta` ruhet. Dalja jep `INCREMENTAL`, një rillogaritje dhe një ripërdorim. Para dhe pas ka dy misione të realizueshme dhe zero përfundime të vëzhguara. Kostoja operative rritet 4 → 10, risku bie 0,20 → 0,04 dhe pikët shkojnë 42,894 → 37,53. Shpjego pse një plan i vlefshëm mund të kushtojë më shumë kur mbyllet rruga e shpejtë.

**Kodi.** Ndiq `CivilizationOptimizer.optimize` deri te `PreventiveSupplyPlanner`, `ResourceAllocator` dhe `MissionScheduler`. Pastaj ndiq `Session.apply` te `EventProcessor`, `PlanInvalidationDetector` dhe `IncrementalReplanner`. Trego ku `StockReservations` kontrollon lëvizjet e planifikuara dhe ku Monte Carlo vlerëson një itinerar. [Arkitektura](final-report.md#arkitektura)

## Shembuj për t’i llogaritur me dorë

| Algoritmi | Llogaritja për mbrojtje |
| --- | --- |
| Dijkstra | Në Main, Aster → Borealis → Cygnus kushton 4+2=6. Skaji direkt kushton 7. Ndiq etiketat 0, 4 dhe 6 dhe shpjego pse marrim minimumin nga radha. |
| Rutimi shumëobjektiv | Në një shembull ilustrues, rruga A zgjat 4 orë dhe përdor 8 karburant, B zgjat 6 dhe përdor 2. Për w_t=1, w_f=0 fiton A. Për w_t=1, w_f=1 kostot bëhen 12 dhe 8, prandaj fiton B. Probabilitetet shumëzohen përgjatë itinerarit dhe −log i bën të mbledhshme. |
| Parashikimi | Stoku 10 000 dhe konsumi neto 400/ditë japin 25 ditë ose 600 orë deri në shterim, sipas ritmit konstant. Misioni parandalues duhet të mbërrijë më herët. |
| Min-Cost Flow | Për dy furnizues dhe dy marrës me nga një njësi, matricën e kostos merre (1,2) dhe (2,10). Zgjedhja e parë 1 e detyron çiftin 10. Harku i kundërt e liron atë dhe dy çiftet me kosto 2 japin optimumin 4. |
| Greedy | Nëse misioni fleksibël me afat 4 ka prioritet 2 dhe urgjenti me afat 1 ka prioritet 1, heuristika merr fleksiblin së pari. Enumerimi i rendit të kundërt mund t’i realizojë të dy. Kontrollo kohën e kthimit në origjinë. |
| Knapsack | Buxheti 50 dhe kandidatët (10,60), (20,100), (30,120). Raporti përfitim/kosto merr dy të parët dhe fiton 160. DP gjen 20+30=50 dhe 100+120=220. Gjendja me kosto më të madhe dhe përfitim jo më të madh mund të hiqet. |
| Monte Carlo | Për segmente me mbijetesë 0,80 dhe 0,75, suksesi analitik është 0,60 me pavarësi. Numëro mbërritjet në afat kundrejt të gjitha provave dhe shpjego pse statistikat e kohës përdorin vetëm mbërritjet. |

## K14, kontributi kandidat

Shpjego ndryshimin nga baza me tre hapa. (1) Ndërto një indeks rrugë/anije/mision/inventar → caktime. (2) Përhape pavlefshmërinë te pasardhësit që varen nga pozicioni, ora dhe karburanti i së njëjtës anije. (3) Ngarko rezervimet e caktimeve të vlefshme dhe kërko vetëm për punët që mbeten. Baza e plotë i liron të gjitha rezervimet opsionale para kërkimit. Trego shembullin lokal të demos dhe pse `survey` mund të ruhet.

**Fallback.** Dy rrugë paralele kanë kapacitet 4 secila. Misioni me prioritet 9 dhe ai me prioritet 2 kërkojnë nga 4 njësi. Mbyllja heq rrugën e misionit me prioritet 9. Ruajtja e rezervimit të misionit me prioritet 2 e zë plotësisht alternativën. Riparimi lokal humb misionin me prioritet 9 dhe aktivizon riplanifikimin e plotë. Ai liron rezervimin opsional dhe i jep alternativën misionit me prioritet 9. Në mbrojtje, argumento si kjo ruan kufijtë, pse kërkon një përpjekje shtesë dhe kur ruajtja e një caktimi të vlefshëm është më e kushtueshme. [Testi](../src/test/java/chronosnexus/IncrementalReplannerTest.java) · [Krahasimi](incremental-replanning.md)

Përgatit shpjegimin me fjalët e tua. Identifiko pjesën që është ndryshuar kundrejt bazës, një rast ku ndihmon dhe një rast ku humb. K14 paraqitet si kandidat dhe vlerësimi i kontributit varet nga shpjegimi yt.

## Pyetje të mundshme

| Pyetja | Përgjigjja që duhet të shpjegosh |
| --- | --- |
| Pse jo Dijkstra direkt mbi harqe negative? | Me kosto negative etiketa e vendosur mund të ulet më vonë. Potencialet e bëjnë koston reziduale të arritshme jonegative dhe diferenca skaj-më-skaj është konstante për çdo shteg. |
| A është orari optimal? | Greedy pranon një kandidat të realizueshëm sipas rendit dhe kufizimeve. Shembulli me dy misione dëshmon se rendi lokal mund të humbë realizueshmëri globale. |
| Pse ruan caktime që mund të jenë më të kushtueshme? | Ripërdorimi stabilizon orarin dhe shmang kërkime. Një shkurtore e rihapur mund ta ulë koston vetëm po të lirohet caktimi. Krahasimi mati kosto 12 kundrejt 2. |
| Pse pikët mund të rriten ndërsa misionet bien? | Rezultati peshon 12 terma, përfshirë koston dhe riskun. Prandaj paraqiten edhe misionet, prioriteti dhe mungesat veçmas. |
| Pse cache-i është i fikur? | Në SMALL shmangu 95,1% të llogaritjeve, por efekti në kohë ishte i vogël. Në MEDIUM arriti ngjarjet, ndërsa të gjitha provat arritën 120 s. Kriteri i aktivizimit nuk u plotësua. |
| Çfarë mat K18? | Afatin dhe heap-in e paracaktuar. Vetëm SMALL e përfundoi ciklin. Heap-i i kampionuar nuk mat memorien totale të procesit. |
| Çfarë ndryshoi pas optimizimit të fluksit? | Në 200 grafe të vogla u ruajt objektivi dhe pati 21,8% më pak relaksime. LARGE dhe EXTREME prapë u ndalën gjatë planit fillestar. |

## Checklistë për ditën e mbrojtjes

- Konfirmo JDK 21, build-in, dy demot dhe commit-in e miratuar.
- Mbaj raportin, matricën K1–K18 dhe CSV-të e publikuara të hapura lokalisht.
- Ushtro shembullin me bllokim, ruajtjen e rezervimit dhe fallback-un pa lexuar pseudokodin.
- Raporto timeout-et dhe kufizimet e K1, K16 dhe K18. Përdor matjet e ruajtura për prezantim pa pritur një benchmark të madh gjatë demonstrimit.
- Kontrollo formatin dhe mënyrën e dorëzimit sipas udhëzimit të profesorit.

[Raporti teknik](final-report.md) · [Matrica e kërkesave](requirements-audit.md)
