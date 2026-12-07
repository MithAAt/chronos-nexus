# Alokimi dhe parashikimi i burimeve

Kjo fazë zbaton K5 në modelin e deklaruar më poshtë dhe jep evidencë të pjesshme për K11. Fluksi me kosto minimale është teknika e dytë për K13, pas Dijkstra-s. Analiza kontribuon në K15.

## Parashikimi

Për stokun fillestar S, prodhimin ditor P, konsumin ditor C, kapacitetin B dhe horizontin H në ditë:

```text
net          = P - C
raw          = S + H × net
endingStock  = max(0, min(B, raw))
unmetDemand  = max(0, -raw)
overflow     = max(0, raw - B)
dispatchable = min(S, endingStock)
depletion    = floor(24 × S / (C - P)), if C > P
```

Ritmet neto supozohen konstante. Stoku kufizohet nga zeroja dhe kapaciteti. Dërgesat përdorin vetëm stokun aktual dhe mbrojnë nevojën lokale deri në fund të horizontit. Prodhimi i ardhshëm mund të rrisë stokun e projektuar. `BigInteger` ruan sasitë edhe kur rezultati tejkalon `long`.

## Alokimi me kosto minimale

Çdo pikë identifikohet nga nyja dhe pronari i inventarit. Për çdo burim, rrjeti ruan drejtimin dhe ID-të e rrugëve të hapura. Një burim artificial lidhet me çdo furnizues me kapacitetin e stokut të dërgueshëm. Çdo marrës lidhet me fundin artificial me minimumin mes mungesës dhe kapacitetit të inventarit. Transferimet lokale mes pronarëve në të njëjtën nyjë lejohen.

Objektivi së pari maksimizon sasinë e furnizuar. Mes flukseve me të njëjtën sasi, minimizon shumën e penaliteteve për njësi të furnizuar `1 − importance`, pastaj koston e transportit. Kostoja për njësi në një segment është distanca + karburanti + koha e pritshme + risku, me një pikë për njësi të secilës metrikë. Këto dy kosto përbëjnë një çift të krahasuar sipas rendit leksikografik. Teprica mbi kapacitet raportohet nga parashikimi. Humbjet në transport mbeten jashtë objektivit.

```text
route budgets = open directed route capacities
for each resource in the requested order:
    forecast stock and create source, route, and sink arcs
    initialize potentials (Bellman–Ford once if an active arc has negative cost)
    while Dijkstra with potentials finds a residual source-to-sink path:
        update the potentials using the reduced distances
        augment by the smallest remaining capacity on that path
        update forward and reverse capacities
    decompose positive flow into donor-to-recipient paths
    deduct route usage from the shared budgets
    report amounts, route IDs, deadlines, and potential travel feasibility
```

Fluksi ruhet në çdo nyjë. Harqet e hyrjes dhe daljes kufizojnë sasitë te furnizuesit dhe marrësit. Harqet e kundërta mund të zhbëjnë zgjedhje të mëparshme. Nisja me fluks zero dhe shtimi në shtegun rezidual me koston më të ulët ruajnë koston minimale për sasinë e arritur. Kur s'ka më shteg rezidual, sasia është maksimale.

## Kompleksiteti dhe kufizimet

Për një burim, N = V + 2 nyje dhe A = O(E + S) harqe, ku S është numri i pikave të inventarit. Bellman–Ford për çdo kërkim kushtonte deri O((I+1)NA) me I shtime. Dijkstra me potenciale kushton deri O((I+1)(N + A log(A+1))) pas inicializimit O(N) për kostot jonegative të alokimit. Në rrjete me kosto negative fillestare shtohet një Bellman–Ford deri O(N(N+A)). Për fluks të plotë F, I ≤ F, ndaj kufiri është pseudopolinomial. Kur mungon kërkesa ose furnizuesi, optimizimi kapërcehet. Zbërthimi eliminon të paktën një hark pozitiv për propozim dhe kushton deri O(A(N+A)). Hapësira e punës është O(N+A), plus hyrjet dhe propozimet. Kostot mblidhen për të gjitha burimet. Gjatësia e numrave arbitrarë ndikon në koston reale aritmetike.

Kapaciteti për një përshkim përdoret si buxhet total konservativ në horizont. Një njësi burimi përdor një njësi kapaciteti. Burimet e përpunuara më herët mund ta konsumojnë buxhetin para të tjerave. Optimumi vlen për secilin burim me buxhetin e mbetur. Planet e veçanta mbi të njëjtën gjendje kanë nevojë për rezervime të përbashkëta. Alokuesi nuk ndryshon inventarin.

Afati është ora e shterimit pa furnizim. Propozimet me kohë udhëtimi brenda afatit janë kandidatë për K6. Një propozim i vonuar shënohet veçmas dhe s'numërohet te sasia potencialisht në afat. Fluksi mund të zgjedhë rrugë të lirë e të vonuar edhe kur ekziston një alternativë më e shpejtë. K6 duhet të kontrollojë nisjen, anijen, hapësirën e lirë të magazinës në mbërritje dhe alternativat e shpejta. Deri atëherë K11 mbulohet pjesërisht.

## Evidenca

`StockForecasterTest` riprodhon shembullin 10 000 / 400 = 25 ditë dhe verifikon kapacitetin, rrumbullakimin dhe kufijtë numerikë. `ResourceAllocatorTest` kontrollon 50 njësi me afat 192 orë pas matjes, kërkesën konkurruese, kufijtë, rrugët e bllokuara dhe mungesat e pambuluara. Në rastin me dy furnizues e dy marrës, optimumi i njohur është 4 pikë dhe përputhja e parë pa rishikim kushton 11. [Korrektësia dhe matjet pas optimizimit](min-cost-flow-optimization.md)
