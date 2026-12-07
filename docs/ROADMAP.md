# Plani i zhvillimit

Puno sipas varësive. Çdo detyrë e zbatimit ka objektiv, teste dhe PR të vetin. [Kriteret e pranimit](requirements.md) përcaktojnë kur mund të mbyllet një kërkesë.

| Faza | Detyrat | Varësitë | Statusi dhe evidenca |
| --- | --- | --- | --- |
| Testet bazë | Vendos JUnit dhe mbulo sjelljen e grafit. | Demoja fillestare | E integruar në PR #2, merge `92973ec`. 10 teste regresive. |
| Modeli dinamik | Zgjero peshat, pasigurinë dhe disponueshmërinë. Dallo rrugët paralele me ID. | Testet bazë | E integruar në PR #3, merge `360e944`. 33 teste kaluan në `main`. Mbulim i pjesshëm për K1, K2, K8 dhe K12. |
| Rrjedha e zhvillimit | Udhëzime, kritere pranimi, roadmap dhe CI. | Modeli dinamik i integruar | E integruar në PR #4, merge `80ebfdc`. CI kaloi në PR. |
| Planifikimi i itinerarit | Përcakto kontratën e rezultatit, ruaj identitetin e segmenteve dhe implemento një planifikues me kosto jonegative. Testo rrugët e bllokuara, paralelet dhe destinacionin e paarritshëm. Pastaj shto profile me objektiva të shumtë. | Modeli dinamik dhe rrjedha e zhvillimit | Planifikuesi bazë u integrua në PR #5, merge `cdea4d8`. Profilet për K4 u integruan në PR #6, merge `1297983`. [Evidenca](route-planning.md) mbulon K4 dhe kontribuon pjesërisht në K3, K12, K13 dhe K15. |
| Planetët dhe burimet | Zgjero planetët. Modelo kolonitë, stacionet dhe inventarët. Shto një skenar sintetik. | Modeli dinamik | E integruar në PR #7, merge `4a770b5`. [Modelet dhe testet](resource-model.md) japin evidencë për K2. |
| Anijet, misionet dhe ngjarjet | Modelo anijet, misionet dhe ngjarjet dhe verifiko referencat në një skenar të integruar. | Planetët dhe burimet, modeli dinamik | E integruar në PR #8, merge `3eac8d3`. [Modelet dhe skenari sintetik](mission-model.md) plotësojnë K2. |
| Alokimi dhe parashikimi | Modelo flukset e burimeve dhe mungesat. Shto një teknikë alokimi, verifiko ruajtjen e sasive, parashiko mungesat dhe llogarit nevojat për dërgesa. | Entitetet dhe planifikimi i itinerarit | E integruar në PR #9, merge `f41cada`. [Parashikimi dhe fluksi me kosto minimale](resource-allocation.md) japin evidencë për K5 dhe kontribut për K11, K13 dhe K15. |
| Planifikimi i misioneve | Cakto anije dhe kohë duke verifikuar kapacitetin, prioritetin dhe afatet. Lidh dërgesat parandaluese me orarin. | Entitetet, itinerari dhe alokimi | E integruar në PR #10, merge `b95ad61`. [Greedy dhe furnizimi parandalues](mission-scheduling.md) japin evidencë për K6 dhe K11 në skenarët e testuar dhe për teknikën e tretë të K13. |
| Përzgjedhja e infrastrukturës | Modelo variantet, ndikimet dhe buxhetin. Krahaso përzgjedhjen me optimumin në raste të vogla. | Entitetet dhe metrika e vlerës | E integruar në PR #11, merge `ef413ca`. [Programimi dinamik 0/1 Knapsack](infrastructure-optimization.md) jep evidencë për K7, K13 dhe K15. |
| Ngjarjet dhe pavlefshmëria | Përpuno ngjarjet dhe identifiko ndikimet në caktimet dhe rezervimet ekzistuese. | Alokimi dhe planifikuesit | E integruar në PR #12, merge `ce3f531`. [Evidenca](event-processing.md) mbulon K8–K9 në modelin e testuar. |
| Riplanifikimi inkremental | Rillogarit vendimet e prekura dhe krahaso përditësimin e pjesshëm me rillogaritjen e plotë. | Ngjarjet dhe pavlefshmëria | E integruar në PR #13, merge `0f26989`. [Riparimi selektiv dhe matjet](incremental-replanning.md) japin evidencë për K10 dhe dokumentojnë kandidatin për K14. |
| Vendimmarrja nën pasiguri | Përdor kufijtë kohorë dhe probabilitetet në zgjedhjen e rrugëve e misioneve. Krahaso skenarët deterministë me skenarët me pasiguri. | Itinerari, misionet dhe skenarët e ngjarjeve | E integruar në PR #14, merge `e9d31f2`. [Monte Carlo dhe krahasimi i politikave](uncertainty-simulation.md) japin evidencë për K12 në modelin e testuar. |
| Integrimi i civilizimit | Koordino planifikuesit, raportin e vlerësimit dhe ngjarjet mbi një plan të përbashkët. | Algoritmet kryesore | E integruar në PR #15, merge `9a82ecc`. [Demoja dhe testet](civilization-optimizer.md) lidhin evidencën e K2 dhe K4–K13. |
| Gjeneratori dhe benchmark-u | Gjenero katër profile, kufizo kohën dhe heap-in, eksporto matjet në CSV. | Integrimi i civilizimit | E integruar në PR #16, merge `bef7551`. [Gjeneratori dhe prova SMALL](dataset-benchmark.md). |
| Eksperimentet e shkallëzimit | Përsërit matjet në katër profile, krahaso me bazat dhe dokumento rastet që tejkalojnë kufijtë. | Gjeneratori dhe benchmark-u | E integruar në PR #17, merge `5b481b0`. SMALL përfundoi dy herë brenda buxhetit. MEDIUM, LARGE dhe EXTREME arritën kufirin kohor në të dyja provat. K16 është i pjesshëm dhe K18 mbetet i hapur për këto tre profile. [Eksperimentet dhe kufijtë e vëzhguar](performance-results.md) japin evidencë për K1, K3 dhe K15–K18. |
| Optimizimi i fluksit | Përdor potenciale dhe Dijkstra, verifiko objektivin me Bellman–Ford dhe përsërit provat. | Eksperimentet e shkallëzimit | E integruar në PR #18, merge `317706b`. U ulën relaksimet në korpusin e kufizuar. Statuset e profileve mbetën të njëjta. [Krahasimi](min-cost-flow-optimization.md). |
| Optimizimi i planifikimit | Provo cache për kohëzgjatjen e segmenteve në SMALL dhe MEDIUM. | Optimizimi i fluksit dhe provat e mëparshme | E integruar në PR #19, merge `8d7ed26`. Cache-i kurseu llogaritje dhe mbetet i çaktivizuar në përdorimin standard. [Matjet dhe vendimi i aktivizimit](mission-scheduler-optimization.md). |
| Dorëzimi | Përfundo integrimin, README-n teknik, udhëzimet dhe riprodhimin e eksperimenteve. Rishiko evidencën për të 18 kriteret. | Fazat e mësipërme | Në rishikim. [Auditimi K1–K18](requirements-audit.md), [raporti teknik](final-report.md) dhe [udhëzuesi i mbrojtjes](defense-guide.md). |

Analizën e K15 dhe eksperimentet e vogla filloji gjatë implementimit të secilit algoritëm. Për matjet përfundimtare ruaj seed-in, konfigurimin, versionin e kodit dhe rezultatet. Kandidatët për K13 dhe K14 numërohen pas implementimit dhe verifikimit.

## Checklist-a e dorëzimit

- Matrica, raporti teknik dhe udhëzuesi i mbrojtjes janë përgatitur për rishikim.
- Përdor një checkout të pastër të commit-it kandidat për JDK 21, testet, të dyja demot dhe provën e shpejtë SMALL. Kontrollo lidhjet, skemën CSV dhe skedarët e gjurmuar.
- Ruaj kufizimet K1/K16/K18 në raport dhe sqaro gjatë mbrojtjes se buxhetet janë lokale.
- Studenti rishikon raportin, ushtron K14 me shembullin lokal dhe fallback-un, pastaj konfirmon kërkesat praktike të dorëzimit.
- Pas miratimit të PR-së, përdor commit-in e integruar si bazë për paketën e dorëzimit.
