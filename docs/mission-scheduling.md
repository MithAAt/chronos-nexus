# Planifikimi Greedy i misioneve

K6 kërkon caktimin e anijes, kohën, itinerarin dhe trajtimin e misioneve konkurruese. K11 kërkon furnizim paraprak kur parashikohet mungesa. Greedy është zgjedhur si teknikë e shpejtë dhe e shpjegueshme. Ai është teknika e tretë për K13, së bashku me Dijkstra-n dhe fluksin me kosto minimale.

## Strategjia dhe kontrata

`MissionScheduler.schedule` përpunon misionet në pritje, fillimisht sipas prioritetit zbritës, pastaj afatit rritës, rëndësisë zbritëse dhe ID-së. Për çdo anije operative me kapacitetin dhe aftësitë e duhura, `RoutePlanner` propozon rrugët më të shpejta ose me konsum më të ulët, si për pozicionimin pa ngarkesë, ashtu edhe për dërgesën. ID-të e segmenteve mbeten pjesë e rezultatit. Kohëzgjatja e një segmenti në orë të plota është:

```text
ceil(max(expected route hours, distance / spacecraft speed))
```

Kapaciteti i rrugës është buxhet konservativ i njësive të ngarkesës për një plan. Fluturimet pa ngarkesë gjatë pozicionimit nuk e shpenzojnë këtë buxhet. Karburanti i të dyja pjesëve zbritet nga gjendja e parashikuar, pa furnizim automatik. Kërkesa për karburant minimal kontrollohet në origjinë pas pozicionimit. Nga kombinimet e realizueshme zgjidhet ai me mbërritjen më të hershme, pastaj me më pak karburant dhe, në barazim, ID-në më të vogël të anijes. Rezultati jep nisjen e pozicionimit, nisjen me ngarkesë, mbërritjen dhe arsyen e refuzimit kur s'ka kandidat të pranueshëm.

```text
sort pending work by priority, deadline, importance, and ID
initialize projected location, fuel, and ready hour for each ship
for each mission:
    generate fastest and lowest-fuel itineraries for both parts of the trip
    reject combinations violating capability, cargo, fuel, availability, or deadline
    for preventive supply, also check the stock reservation ledger
    select the feasible assignment with earliest arrival
    commit ship state, route cargo budgets, and inventory reservations together
    if no candidate qualifies, report the failed constraint
```

Gjendja e çdo anijeje ruhet në një hartë sipas ID-së dhe përditësohet vetëm kur caktohet një mision. Misioni pasues nis në ose pas mbërritjes dhe përdor vendndodhjen e karburantin e mbetur. Kjo garanton mungesë mbivendosjeje brenda planit. Vendosja e buxheteve sipas ID-së ruan dallimin e rrugëve paralele. Kontrollet para rezervimit sigurojnë që një provë e refuzuar nuk konsumon stok, kapacitet apo anije.

## Furnizimi parandalues

`PreventiveSupplyPlanner.plan` përdor `ResourceAllocator` për sasitë, skajet dhe afatet e propozimeve. Përparësia e misionit vjen nga rëndësia e inventarit në një shkallë 0–1000. Zgjedhja e itinerarit bëhet gjatë planifikimit. Kapaciteti u ngarkohet vetëm itinerareve të pranuara, një herë. Fluturimi parandalues duhet të mbërrijë para orës së afatit, me kufi konservativ prej një ore nga afati i rrumbullakuar i alokuesit.

Regjistri për çdo inventar përdor `StockForecaster` për stokun e dërgueshëm në horizont dhe një `TreeMap` për lëvizjet e rezervuara. Midis orëve të rezervuara, ai projekton stokun me ritmin neto dhe e kufizon në intervalin e magazinës. Për ngarkimet dhe dorëzimet përdor aritmetikë të saktë në të njëzetekatërtat e njësisë. Në të njëjtën orë rezervon fillimisht ngarkimet, pastaj dorëzimet. Çdo rezervim i ri riprovon edhe lëvizjet e pranuara më herët. Kur mbërritja më e hershme s'ka hapësirë, planifikuesi provon edhe mbërritjen më të vonë para afatit. Inventarët dhe anijet hyrëse mbeten të pandryshuara.

## Kompleksiteti dhe kufizimet

Për M misione, S anije, V nyje, E rrugë dhe B lëvizje të rezervuara në inventarët e një kandidati, renditja kushton O(M log M). Për çdo çift mision–anije, kryhen deri katër kërkime në graf dhe një numër konstant kombinimesh. Me operacione numerike të numëruara njësi, kufiri i planifikuesit është O(M log M + MS(V + E log(E+1) + B)). Kur s'ka anije ose të gjitha s'kalojnë kontrollin fillestar, kërkimet në graf kapërcehen. Hapësira ndihmëse është O(M + S + V + E), plus segmentet e itinerareve të pranuara. Alokimi paraprak ka [kompleksitetin e vet](resource-allocation.md). Numrat me saktësi arbitrare kanë kosto që varet nga gjatësia e tyre.

Greedy s'garanton optimum global. Ai provon vetëm dy objektiva individualë për rrugët dhe, kur ka inventar, deri dy momente nisjeje për secilin kombinim. Mund të humbasë një rrugë me kompromis më të mirë ose një nisje të ndërmjetme të vlefshme. Nuk ndan ngarkesat e propozuara në fluturime më të vogla dhe nuk rishpërndan sasinë kur një propozim dështon. Buxhetet e rezervimeve vlejnë brenda një thirrjeje. Misionet hyrëse që përdorin API-n bazë marrin kontrollet e flotës dhe rrugëve. Kontrolli i inventarit bëhet për propozimet parandaluese me inventarët burim dhe destinacion. Ekzekutimi real dhe ngjarjet dinamike mbeten për fazat pasuese.

## Evidenca

- `MissionSchedulerTest` mbulon rendin e prioriteteve dhe afateve, pozicionimin, mbivendosjet, karburantin, aftësitë, anijet e padisponueshme, rrugët e bllokuara dhe buxhetet e ndara mes anijeve. Në një shembull me një anije dhe dy misione, Greedy pranon 1. Enumerimi i dy rendeve gjen një rend që pranon të dy.
- `PreventiveSupplyPlannerTest` verifikon dërgesën e 50 njësive para afatit në orën 192, skenarin pa mungesë, skenarin pa anije operative dhe ndalimin e rezervimeve të dyfishta të stokut ose magazinës. Kjo jep evidencë për K6 dhe K11 në modelin e testuar. Matjet me madhësi në rritje mbeten për K16.

[Matjet me dhe pa cache të kohëzgjatjeve](mission-scheduler-optimization.md)
