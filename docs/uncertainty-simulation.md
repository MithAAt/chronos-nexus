# Pasiguria e itinerareve (K12)

`MonteCarloSimulator` vlerëson një itinerar të fiksuar. `MissionUncertaintyPlanner` krahason dy politika mbi të njëjtët kandidatë për një mision në pritje dhe një anije. Gjendja e grafit, inventarëve dhe orareve nuk shkruhet.

## Modeli dhe formulat

Për kufijtë a dhe b dhe mesataren m të deklaruar në `Route`, përdoret X = a + (b − a)U^k, me U uniforme në [0, 1) dhe k = (b − m)/(m − a). Nga E[U^k] = 1/(k+1) del E[X] = m edhe për intervale asimetrike. Kur mesatarja barazohet me një kufi, shpërndarja përqendrohet te ai kufi. Koha efektive e segmentit është max(X, distancë/shpejtësi), në orë të vazhdueshme. Kufiri fizik i anijes mund ta rrisë mesataren efektive. Modeli determinist përdor max(m, distancë/shpejtësi), që është një vlerë nominale dhe mund të ndryshojë nga mesatarja e kohës efektive.

Dështimi i segmentit është një provë Bernoulli me probabilitetin e deklaruar. Supozohet pavarësi ndërmjet përshkimeve dhe ndërmjet dështimit e kohës. Një segment i bllokuar ose me probabilitet dështimi 1 e bën të pamundur mbërritjen. Besueshmëria e anijes përdoret si kusht i misionit. Dështimet e anijes, korrelacionet mes rrugëve dhe riprovimet pas dështimit janë jashtë këtij modeli.

```text
for each seeded trial:
    elapsed = 0
    for each segment of repositioning and delivery:
        stop this trial if the segment fails
        elapsed += max(sampled travel time, distance / spacecraft speed)
    if all segments succeeded:
        record elapsed and max(0, elapsed - available hours)
        count on-time arrivals when elapsed <= available hours
return empirical probabilities, analytical survival, and conditional travel statistics
```

Probabilitetet e suksesit, mbërritjes në afat dhe mbërritjes me vonesë pjesëtohen me të gjitha provat. Minimumi, maksimumi, mesatarja, devijimi standard dhe vonesa mesatare jepen vetëm për përshkimet e suksesshme. Vonesa mesatare përfshin zero për mbërritjet në afat. Kur nuk ka sukses, statistikat kohore mungojnë. Suksesi analitik është prodhimi i probabiliteteve të mbijetesës së segmenteve. Për një segment me a=2, m=4, b=10 dhe pa dështime, P(X ≤ 3) = 0.5. Ky rast dhe produkti 0.8 × 0.75 = 0.6 verifikohen me provë me seed fiks dhe toleranca më të gjera se luhatjet tipike të kampionimit.

## Vendimmarrja dhe kompleksiteti

Ripërdoret Dijkstra për deri tri rrugë për secilën pjesë të udhëtimit, sipas kohës nominale, karburantit dhe penalitetit të besueshmërisë −log(1 − p). Krahasohen deri nëntë çifte pozicionim–dërgesë. Të dyja politikat respektojnë disponueshmërinë e anijes, aftësitë, ngarkesën e anijes dhe rrugëve, karburantin, drejtimin, rrugët e hapura dhe afatin nominal. Dështimi stohastik ose vonesa mbeten të mundshme edhe kur afati nominal plotësohet. Rasti determinist minimizon kohën nominale dhe pastaj karburantin. Politika e pasigurisë maksimizon frekuencën e mbërritjes në afat, pastaj frekuencën e suksesit, pastaj përdor kriteret deterministe. Renditja është për kandidatët e gjetur dhe mund të ndikohet nga kampionimi. Ky vlerësim nuk rezervon kapacitet për misione të tjera.

Për N prova dhe L segmente, një simulim kushton O(NL) në rastin më të keq dhe O(L) hapësirë, pa ruajtur çdo kampion. Për dështim të sigurt përfundon pas kontrollit O(L). Për një destinacion të paarritshëm kryhen vetëm kërkimet në graf. Gjashtë kërkimet kanë bashkë kufirin O(V + E log(E+1)) sepse numri i tyre është konstant, me O(V + E) hapësirë pune. Shtimi i simulimeve për C kandidatë kushton O(CNL), ku L është gjatësia maksimale. Matja e shkallëzimit mbetet për K16.

## Krahasimi i riprodhueshëm

20 000 prova për kandidat, seed 1206, afati 9 orë. Kostoja nominale operative është koha nominale shumëzuar me tarifën 2 për orë. Karburanti jepet veçmas.

| Politika | Rruga | Sukses i simuluar | Sukses analitik | Në afat | Me vonesë | Orë mesatare | Vonesë mesatare | Karburant | Kosto nominale |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Deterministe | 1 | 0.64895 | 0.65 | 0.64895 | 0 | 3.9895 | 0 | 3 | 8 |
| Me pasiguri | 2 | 0.97865 | 0.98 | 0.83210 | 0.14655 | 6.0216 | 0.2139 | 4 | 12 |

Rruga 1 ka kohë nominale 4 orë dhe më pak kosto. Rruga 2 ka kohë nominale 6 orë, por zgjedhet nga politika me pasiguri sepse jep më shumë mbërritje në afat.

```powershell
mvn clean test
java -cp "target/classes;target/test-classes" chronosnexus.UncertaintyComparison
```
