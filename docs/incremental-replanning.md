# Riplanifikimi inkremental

`IncrementalReplanner` riparon oraret ekzistuese për K10 dhe jep një kandidat të argumentuar për K14. Ai përdor përpunuesin e ngjarjeve, detektorin e pavlefshmërisë dhe të njëjtin planifikues Greedy si baza e plotë. Planifikuesi i rrugëve vazhdon të përdorë Dijkstra.

## Strategjia dhe kontrata

Indeksi i kundërt lidh ID-të e rrugëve, anijeve, misioneve dhe çelësat e inventarit me caktimet që varen prej tyre. Një hartë tjetër lidh çdo mision me pasuesin në të njëjtën anije. Ndikimet e drejtpërdrejta dalin nga kërkimi i çelësit të ngjarjes. Kontrolli i orarit riprodhon rezervimet e stokut dhe kapacitetit dhe gjen caktimet e pavlefshme. Prej tyre, një radhë përhap ndikimin tranzitiv te pasuesit e anijes. Caktimet e prekura që mbeten të realizueshme ruhen, edhe kur shënohen për rishikim.

```text
apply the validated event
look up direct dependents in the reverse index
validate the current schedule and propagate invalidity through ship successors
freeze completed and valid started assignments
keep other valid assignments for the selective attempt
seed projected ship locations, fuel, time, cargo and inventory with fixed assignments
schedule only remaining pending jobs under the current state and time
validate the merged result
if invalid or a formerly scheduled future mission is lost:
    release optional reservations and run the same scheduler for all future jobs
validate the final schedule and rebuild the index
```

Baza e plotë i lëshon rezervimet opsionale në fillim. Ajo ruan të njëjtat caktime të detyrueshme dhe respekton të njëjtat kufizime. Nëse edhe ajo s'mund ta caktojë një mision, rezultati jep arsyen e planifikuesit. Caktimi i ruajtur mbetet i njëjti objekt, me orët, anijen dhe itinerarin e tij. Riparimi vendos punën e re pas caktimit të fundit të ruajtur për atë anije. Kjo shmang mbivendosjen dhe mund të lërë boshllëqe të papërdorura. Anijet me fluturim të ndërprerë nuk kthehen në përdorim brenda këtij sesioni, sepse nuk ka telemetri të re për pozicionin dhe karburantin e tyre. Ndërprerjet raportohen veçmas.

Rezervimet e ruajtura ngarkohen përpara kërkimit të alternativave. Një segment i kryer nuk shpenzon buxhetin e mbetur të rrugës. Për inventarët, të dyja strategjitë përdorin të njëjtin regjistër. Lëvizjet para vëzhgimit konsiderohen të përfshira në stokun e vëzhguar. Kontrolli përdor stokun dhe hapësirën e projektuar në orët e rezervuara. Ai nuk zbaton lëvizjet në inventarin real. Kjo fazë riparon propozimet ekzistuese dhe rishqyrton misionet e lëna pa caktim. Ajo nuk gjeneron propozime të reja furnizimi kur parashikimi ndryshon, nuk ndan ngarkesat dhe nuk zëvendëson simulimin e fluturimeve.

## Korrektësia, kompleksiteti dhe kufizimet

Kur mbahet një caktim, validimi konfirmon rrugët, orën, gjendjen e anijes dhe rezervimet sipas modelit të ngjarjeve. Nëse bie një paraardhës, ruajtja e misionit pasues nuk lejohet pa një plan të ri. Planifikuesi llogarit pozicionin dhe karburantin e mbetur nga caktimet e fiksuara. Ai shton vetëm caktime që kalojnë kontrollet e flotës, të rrugëve dhe të inventarit. Validimi i dytë kontrollon planin e kombinuar para pranimit. Optimumi global nuk garantohet. Kur një alternativë më e lirë hapet, një caktim ende i vlefshëm mund të ruhet me kosto më të lartë.

Për M caktime dhe L segmente, ndërtimi i indeksit kushton O(M + L) kohë të pritshme dhe hapësirë. Kërkimi i drejtpërdrejtë kushton O(k) për k lidhje të gjetura, dhe përhapja O(a + e_a) për a vendime e lidhjet e tyre pasuese. Validimi i gjendjes ende skanon planin dhe riprodhon inventarët, me O(M + L + B), ku B është puna e riprodhimit dhe mund të jetë O(M²) për inventarë të përbashkët. Në rastin lokal, vetëm q misione të liruara ose të pambuluara i kalojnë kërkimit Greedy të rrugëve. Me S anije, V nyje dhe E rrugë, termi i kërkimit është O(q S (V + E log(E+1))) plus renditja dhe provat e inventarit. Në rastin e keq, një përpjekje lokale ndiqet nga riplanifikimi i plotë. Hapësira është O(M + L + S + V + E), plus hyrjet e inventarit dhe rezultatet. Nuk është matur një shpërndarje skenarësh për të nxjerrë një kosto mesatare teorike.

## Matjet e riprodhueshme

Matje lokale në Windows, JDK 21.0.10, me 30 çifte nxehjeje dhe 101 çifte të matura për skenar. Rendi i dy strategjive alternohet dhe çdo provë nis nga një kopje e re e skenarit. Mediana me `System.nanoTime` përfshin zbatimin e ngjarjes, kërkimin në indeksin ekzistues, validimin, planifikimin, rindërtimin e indeksit dhe metrikat. Krijimi i skenarit, plani dhe indeksi fillestar kryhen para matjes. Kohët e skenarëve të vegjël janë orientuese. Vlerat mbeten të ndjeshme ndaj mjedisit dhe nuk provojnë shkallëzim në K16.

Rillogaritjet numërojnë misionet e provuara, përfshirë ato që përfundojnë pa caktim dhe të dyja përpjekjet kur aktivizohet baza e plotë. Prioriteti është shuma e prioriteteve të caktimeve. Kostoja përmbledh orët operative, përfshirë pozicionimin, shumëzuar me koston orare të anijes. Njësitë e pambuluara në skenarin e inventarit përdorin ritmet e vëzhguara dhe horizontin, duke zbritur dërgesat e planifikuara. Kjo metrikë vlerëson planin dhe nuk është rezultat i një ekzekutimi fizik.

| Skenari | Strategjia | Rillogaritur | Ripërdorur | Të realizueshme | Prioriteti | Kostoja | Njësi të pambuluara | Mediana µs |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Bllokim lokal | Inkremental | 2 | 1 | 3 | 21 | 12.0 | 0 | 443.6 |
| Bllokim lokal | I plotë | 3 | 0 | 3 | 21 | 12.0 | 0 | 476.2 |
| Kapacitet i përbashkët | Inkremental me kalim te i ploti | 3 | 0 | 1 | 9 | 4.0 | 0 | 262.0 |
| Kapacitet i përbashkët | I plotë | 2 | 0 | 1 | 9 | 4.0 | 0 | 191.3 |
| Shkurtore e rihapur | Inkremental | 0 | 1 | 1 | 9 | 12.0 | 0 | 56.9 |
| Shkurtore e rihapur | I plotë | 1 | 0 | 1 | 9 | 2.0 | 0 | 94.1 |
| Rënie stoku | Inkremental me kalim te i ploti | 2 | 0 | 0 | 0 | 0 | 4 | 254.7 |
| Rënie stoku | I plotë | 1 | 0 | 0 | 0 | 0 | 4 | 174.4 |

Rasti lokal kursen një rillogaritje me të njëjtën cilësi në metrikat e matura. Në rastin e kapacitetit, riparimi provon një mision para se të kalojë te baza, prandaj kryen tri përpjekje kundrejt dy. Në rastin e shkurtores, ruajtja shmang rillogaritjen, por kostoja operative mbetet 12 kundrejt 2. Rënia e stokut lë 4 njësi të pambuluara me të dyja strategjitë.

```powershell
mvn clean test
java -cp "target/classes;target/test-classes" chronosnexus.ReplanningComparison
```

## Shembull për mbrojtje dhe vendimet studentore

1. Nis me tri misione. Anija Alpha kryen `first` dhe pastaj `next`. Anija Beta kryen `independent` në një rajon tjetër të grafit.
2. Blloko rrugën 1. Indeksi gjen `first`. Lidhja e anijes përcjell ndikimin te `next`, sepse ai varet nga vendndodhja e Alpha-s pas misionit të parë.
3. Mbaj orarin dhe rezervimet e `independent`. Zëvendëso rrugën e misionit të parë me segmentet 2 dhe 3, pastaj planifiko sërish misionin pasues.
4. Krahaso 2 rillogaritje dhe 1 ripërdorim me 3 rillogaritje të bazës. Të dyja ruajnë tri misione, prioritetin total 21 dhe koston 12.
5. Shpjego zgjedhjet që duhen kuptuar dhe miratuar nga studenti. Orari ruhet kur mbetet i realizueshëm. Humbja e një misioni të planifikuar nis riplanifikimin e plotë. Një anije e ndërprerë kërkon gjendje të re të konfirmuar. Shembulli i shkurtores demonstron koston e preferencës për stabilitet.

Kontributi i propozuar është kombinimi, për këtë projekt, i indeksimit të burimeve të përbashkëta, përhapjes tranzitive te pasuesit, rezervimit të caktimeve të fiksuara dhe kalimit te baza e plotë. Dijkstra, Greedy dhe teknikat e indeksimit janë metoda të njohura. K14 mbetet kandidat për miratimin dhe shpjegimin e studentit, pa pretendim për origjinalitet në literaturë.
