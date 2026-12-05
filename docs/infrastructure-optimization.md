# Përzgjedhja e infrastrukturës me 0/1 Knapsack

K7 kërkon përzgjedhjen e objekteve brenda një buxheti. Programimi dinamik jep optimumin për modelin e deklaruar dhe është teknika e katërt për K13. Analiza më poshtë kontribuon në K15.

## Hyrjet dhe kontrata

`InfrastructureCandidate` ruan ID unike brenda listës, vendndodhjen e regjistruar në graf dhe llojin e objektit. Llojet janë central energjie, fermë, spital, fabrikë, sistem mbrojtjeje, stacion kërkimor, port hapësinor dhe objekt minerar. Kostoja dhe buxheti janë numra të plotë jonegativë në njësi të përbashkëta buxheti. Përfitimi strategjik është rezultat jonegativ në pikë dhe koha e ndërtimit matet në ditë të plota jonegative. Ndikimet shtesë mund të kenë shenjë pozitive ose negative. Burimet maten në njësi të burimit në ditë, energjia në njësi energjie në ditë dhe popullsia në banorë. Harta e ndikimeve kopjohet në ndërtim.

Përfitimi duhet të jepet nga skenari si një vlerësim i krahasueshëm mes objekteve. Kandidatët janë të pavarur dhe përfitimet mblidhen. Koha dhe ndikimet mbeten të disponueshme për vlerësim. Kufizimet e vendimit janë buxheti dhe përdorimi i secilit kandidat deri një herë. Varësitë mes objekteve, alternativat që përjashtojnë njëra-tjetrën dhe një afat i përbashkët ndërtimi kërkojnë model më të gjerë.

`InfrastructureOptimizer.optimize` kthen listën e pandryshueshme të investimeve të zgjedhura, koston, përfitimin dhe buxhetin e mbetur. Në barazim të përfitimit preferon koston më të ulët. Ruan rendin e kandidatëve të përzgjedhur sipas hyrjes. Nuk zbaton ndërtimet në graf apo inventar.

## Formula, rindërtimi dhe korrektësia

Me c_i koston, v_i përfitimin dhe b buxhetin e disponueshëm, formula klasike është:

```text
D(0, b) = 0
D(i, b) = D(i - 1, b)                                  if c_i > b
D(i, b) = max(D(i - 1, b), D(i - 1, b - c_i) + v_i)      otherwise
```

Implementimi ruan me `TreeMap` vetëm gjendjet e pakrahasueshme sipas dominimit. Çelësi është kostoja e saktë e kombinimit dhe vlera ruan përfitimin, kandidatin e shtuar dhe lidhjen me gjendjen paraardhëse.

```text
frontier = {cost 0 -> benefit 0}
for each eligible candidate:
    copy the previous frontier for the skip option
    for each previous state whose cost leaves room for the candidate:
        add the candidate once and replace the same-cost state if benefit improves
    discard states with benefit no greater than a cheaper state
select the last state in increasing cost order
follow predecessor links and reverse the selected candidates
```

Çdo gjendje e re shton kandidatin vetëm te një gjendje nga hapi i mëparshëm, edhe nëse kandidati kushton zero. Kjo provon vetinë 0/1. Për çdo nënbashkësi, kandidati i fundit merret ose lihet, prandaj dy kalimet mbulojnë të gjitha zgjedhjet. Gjendja e dominuar mund të zëvendësohet nga një kombinim më i lirë me të paktën të njëjtin përfitim përpara shtimit të kandidatëve të mbetur. Kështu krasitja ruan optimumin. Pas krasitjes përfitimet rriten bashkë me koston, ndaj gjendja e fundit është optimale. Kur të gjithë kandidatët me përfitim pozitiv të përballueshëm hyjnë së bashku në buxhet, zgjedhja e të gjithëve është optimale dhe tabela nuk nevojitet.

## Kompleksiteti dhe memoria

Le të jenë n numri i kandidatëve dhe F madhësia më e madhe e një fronti të ruajtur. Filtrimi dhe rasti kur të gjithë kandidatët e vlefshëm hyjnë në buxhet kanë kohë të pritshme O(n). Dinamika përdor deri O(n F log(F+1)) operacione të hartës dhe rindërtimi O(n). Hapësira është O(n + F + T), ku T numëron gjendjet e krijuara që mund të referohen gjatë rindërtimit. Pa kufi, T është O(n F). Vlerësimet numërojnë krahasimet dhe mbledhjet. Përfitimi total përdor `BigInteger`, kështu që puna aritmetike varet edhe nga gjatësia e tij.

Me buxhet numerik B, F ≤ B+1. Kufiri i kohës është pseudopolinomial sepse varet nga vlera e B, ndërsa paraqitja binare shton vetëm O(log(B+1)) bite. Fronti përdor kostot e arritshme, kështu që një buxhet shumë i madh me pak kombinime nuk krijon një tabelë me madhësi B. Kufiri parazgjedhës i implementimit është 250 000 gjendje të krijuara, i konfigurueshëm përmes konstruktorit me `stateLimit`. Nëse kërkimi e tejkalon, ndërpritet me gabim të qartë, pa kthyer rezultat të pjesshëm. Ky është kufi strukturor. Matjet e kujtesës dhe buxhetet reale mbeten për K16 dhe K18.

## Evidenca

Me buxhet 50, kandidatët (kosto, përfitim) janë (10, 60), (20, 100) dhe (30, 120). Greedy sipas raportit përfitim/kosto merr dy të parët dhe arrin 160. Optimumi merr dy të fundit dhe arrin 220. Testi i enumerimit provon 120 raste me nga 8 kandidatë dhe farë 706. Ai krahason përfitimin dhe koston e zgjidhjes me të gjitha nënbashkësitë. Testet mbulojnë gjithashtu buxhetin zero, investimet falas, hyrjet e pavlefshme dhe një buxhet `Long.MAX_VALUE`. Riprodho provat me `mvn -Dtest=InfrastructureOptimizerTest test`.
