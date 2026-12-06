# Gjeneratori dhe benchmark-u

## Gjenerimi

| Profili | Planetë | Rrugë | Misione hyrëse |
| --- | ---: | ---: | ---: |
| SMALL | 100 | 500 | 50 |
| MEDIUM | 1 000 | 10 000 | 500 |
| LARGE | 10 000 | 100 000 | 5 000 |
| EXTREME | 100 000 | 1 000 000 | 50 000 |

`DatasetGenerator` përdor `SplittableRandom` me seed të deklaruar. Nyjet regjistrohen sipas indeksit. Më pas shtohen shtresa me hapa të alternuar në dy drejtime, duke filluar nga unaza e orientuar. Shtresat shmangin vetëlidhjet dhe dyshet e përsëritura. Ky ndërtim garanton lidhshmëri fillestare dhe alternativa nëse mbyllet rruga e parë. Kostoja e gjenerimit është O(V + E + M) në kohë të pritshme dhe hapësirë, për V planetë, E rrugë dhe M misione. Flota ka maksimumin mes 2 dhe V/50 anijeve.

Planetët çift furnizojnë ushqim, ndërsa planetët tek kanë mungesë në horizontin njëditor. Misionet e kërkuara konkurrojnë me furnizimet parandaluese për flotën, stokun dhe rrugët. Numri akademik i misioneve i referohet hyrjes. Optimizuesi mund të propozojë misione shtesë parandaluese. Skenari ka pesë ngjarje të renditura për bllokim, rënie stoku, dështim anijeje, ndryshim prioriteti dhe afati, dhe rihapje. Dataset-et gjenerohen në memorie.

## Buxhetet para matjes

Dokumenti akademik kërkon buxhet të paracaktuar kohe dhe kujtese pa dhënë kufij numerikë. Mjedisi i provës raportoi Windows 10 x64, 4 procesorë logjikë dhe rreth 15,85 GiB RAM, me rreth 6,26 GiB të lira në kontrollin fillestar.

| Profili | Afati i procesit fëmijë | Kufiri i heap-it JVM |
| --- | ---: | ---: |
| SMALL | 60 s | 512 MiB |
| MEDIUM | 120 s | 768 MiB |
| LARGE | 180 s | 1024 MiB |
| EXTREME | 240 s | 2048 MiB |

Kufijtë janë provizorë. Ata mbajnë heap-in maksimal rreth 13% të RAM-it fizik dhe caktojnë një afat prej maksimumi katër minutash për një ekzekutim. Procesi fëmijë përdor dy procesorë logjikë të deklaruar në JVM, Serial GC, metadata deri 128 MiB dhe memorie direkte deri 64 MiB. Kontrolli para nisjes kërkon edhe 512 MiB mbi kufirin e heap-it. Kur kalon afati, JVM-ja fëmijë ndalet. Kufiri i heap-it mat dhe kufizon memorien Java. Ai nuk kufizon tërë memorien native ose RSS-në e procesit.

## Metoda dhe eksporti

```powershell
mvn clean test
java -cp target/classes chronosnexus.DatasetBenchmark SMALL 2026 64 (git rev-parse HEAD) target/benchmark-small.csv
```

Përdor një shteg të ri për çdo raport CSV. Parametrat janë profili, seed-i, numri i provave Monte Carlo për mision, versioni i burimit dhe skedari i rezultatit. CSV regjistron madhësitë, JVM-në, sistemin, kufijtë, statusin dhe matjet. Gjenerimi, planifikimi fillestar dhe pesë përditësimet maten veçmas me `System.nanoTime`. Afati i procesit përfshin edhe nisjen e JVM-së. Vlera maksimale e heap-it është maksimumi i kampionuar i `MemoryMXBean` çdo 10 ms dhe në kufijtë e fazave. Kampionimi mund të humbasë kulme mes matjeve dhe nuk mat kulmin e RSS-së. Një dështim ose tejkalim eksportohet me statusin dhe matjet e pjesshme që u mblodhën para ndalimit. Matjet e tjera mbeten bosh dhe komanda kthen kod daljeje jo zero.

Rezultatet e cilësisë përfshijnë CivilizationScore, caktimet e realizueshme, prioritetin e mbuluar, mungesën e pambuluar dhe koston operative para dhe pas ngjarjeve. Rillogaritjet dhe ripërdorimet mblidhen për ngjarjet. Numërimi mund të përfshijë të njëjtin mision në disa përditësime. Caktimet dhe furnizimet mbeten plan, ndërsa stoku real ndryshon vetëm kur mbërrin një ngjarje inventari. [Eksperimentet e përsëritura dhe statusi i kërkesave](performance-results.md)

## Prova verifikuese SMALL

Ekzekutim lokal me seed `2026`, `64` prova për mision dhe revision `9a82ecc+working-tree`. Dataset-i i plotë SMALL dha status `OK` me 100 planetë, 500 rrugë dhe 50 misione hyrëse. Kjo provë verifikuese u kufizua te SMALL.

| Metrika | Rezultati |
| --- | ---: |
| Gjenerimi | 83.26 ms |
| Planifikimi fillestar | 438.49 ms |
| Pesë përditësime | 534.61 ms |
| Maksimumi i kampionuar i heap-it | 72679536 byte |
| CivilizationScore fillestar → final | 220.530 → 222.037 |
| Misione të realizueshme fillestare → finale | 9 → 5 |
| Njësi të pambuluara fillestare → finale | 182 → 188 |
| Rillogaritje / ripërdorime | 672 / 18 |

CivilizationScore u rrit ndërsa numri i misioneve të realizueshme ra dhe mungesa u rrit. Prandaj rezultati dhe metrikat përbërëse raportohen së bashku. Një provë SMALL verifikon gjeneratorin dhe eksportin. [Matjet pasuese të shkallëzimit](performance-results.md)
