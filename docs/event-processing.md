# Ngjarjet dinamike dhe kontrolli i vendimeve

Kjo fazë jep evidencë për K8 dhe K9. `EventProcessor` zbaton ngjarjet. `PlanInvalidationDetector` rivlerëson një orar ekzistues ose plan furnizimi parandalues pa krijuar caktime të reja. Varësitë e ekspozuara shërbejnë si hyrje për K10 dhe kandidatin për K14.

## Gjendja dhe rendi i ngjarjeve

`EventProcessor` mban orën dhe regjistrat e anijeve, misioneve, planetëve dhe inventarëve. Rrugët përditësohen te i njëjti ID dhe pozicion në graf. Një inventar identifikohet nga vendndodhja, lloji i pronarit dhe burimi. Çdo ngjarje inventari jep një gjendje të vëzhguar në orën e ngjarjes, me stokun, kapacitetin dhe ritmet e reja. Pyetjet për gjendjen e re të inventarit dhe popullsisë përdorin regjistrat e përpunuesit. Modelet e pandryshueshme që u përdorën për ndërtimin e grafit mbeten kopje të gjendjes së mëparshme.

`process` rendit qëndrueshëm sipas orës dhe ruan rendin e hyrjes për orë të barabarta. Kontrollon entitetet, identitetet dhe kalimet e statusit para shkrimit. Një ngjarje e refuzuar raportohet dhe nuk ndryshon gjendjen ose orën. Ngjarjet e pranuara më herët mbeten të zbatuara. Përpunuesi mbulon disponueshmërinë, riskun dhe kapacitetin e rrugës, gjendjen e inventarit, disponueshmërinë e anijes, kërkesën për mision, prioritetin, afatin dhe statusin. Ai trajton edhe zbulimin e kolonisë dhe ndryshimin e popullsisë.

## Varësitë dhe kriteret e pavlefshmërisë

Për çdo caktim, detektori ekspozon ID-në e misionit dhe anijes, ID-të e segmenteve të pozicionimit dhe dërgesës, inventarët e rezervuar kur ka të tillë dhe misionin paraardhës të anijes.

```text
index the frozen schedule by mission and spacecraft, retaining route and inventory dependencies
for each event in chronological order, breaking ties by input order:
    validate and apply the event, or report rejection
    if examining the resulting state:
        for each decision in its original acceptance order:
            check status, predecessor, availability, deadline and remaining segments
            replay shared cargo and inventory reservations
            classify as invalid, review, unaffected or completed
            retain bookings of accepted decisions in the replay
```

Një rrugë e bllokuar ose kapaciteti i pamjaftueshëm, një anije e padisponueshme, një afat i shkelur, misioni i anuluar ose i dështuar dhe një rezervim inventari i parealizueshëm japin `INVALID`. Caktimi që e ka kaluar mbërritjen e planifikuar kërkon konfirmim përfundimi. Një caktim i pavlefshëm e prek misionin pasues të së njëjtës anije, sepse vendndodhja dhe gjendja e parashikuar s'janë më të garantuara. Segmentet me përfundim para orës së ngjarjes hiqen nga kontrolli i rrugëve. Segmentet që përfundojnë në orën e ngjarjes trajtohen konservativisht si ende të prekshme. Kapacitetet e reja kontrollohen për segmentet e mbetura.

Nëse një caktim ende i përmbush kufizimet, ndryshimi i riskut në një segment të përdorur ose i përparësisë apo afatit të tij jep `REVIEW`. Kjo shënon potencial për rishikim, pa bërë kërkim për një alternativë më të mirë. Ndryshimet përkatëse jashtë varësive të ruajtura mund të krijojnë alternativa që ky kontroll nuk i zbulon. Vendimet që kalojnë kontrollet dhe s'kanë ndryshim të tillë japin `UNAFFECTED`. Një mision i konfirmuar si i përfunduar jep `ELAPSED`.

Rishfaqja e rezervimeve në rendin fillestar i jep të njëjtën përparësi vendimeve që ende vlejnë. Ajo heq rezervimet e misioneve të pavlefshme, prandaj një ngjarje mund të ulë ose të lirojë kapacitetin për misionet e tjera. Inventarët ripërdorin projeksionin nga K6. Lëvizjet para një vëzhgimi të stokut konsiderohen të përfshira në stokun e vëzhguar. Përfundimet e konfirmuara përdorin orët e planit për kontabilizim. Procesori nuk simulon ekzekutimin fizik, pozicionin aktual ose konsumin real të karburantit. Ndryshimet në ritme rillogaritin realizueshmërinë e rezervimeve. Kërkimi i afateve dhe propozimeve të reja nga parashikimi i ndryshuar mbetet për riplanifikim.

## Kompleksiteti dhe evidenca

Për E ngjarje, renditja kërkon O(E log E) kohë dhe O(E) hapësirë ndihmëse. Shumica e përditësimeve janë O(1) mesatarisht përmes hartave dhe indeksit të rrugës. Zbulimi i kolonisë kërkon O(R) për R lloje burimesh të regjistruara aty. Për D vendime dhe L segmente të regjistruara, indeksimi kushton O(D + L) hapësirë dhe kohë të pritshme. Një kontroll kushton O(D + L) operacione bazë, plus O(sum B_i) për riprodhimin e rezervimeve të inventarit, ku B_i është numri i orëve të rezervuara për secilën provë. Ky term mund të jetë O(D²) kur shumë kandidatë përdorin të njëjtin inventar. Hapësira e punës është O(D + L). Analiza numëron operacionet dhe nuk përfshin gjatësinë e numrave arbitrarë.

`EventProcessorTest` demonstron të katër kategoritë, rendin e orëve të barabarta dhe ruajtjen e gjendjes kur një ngjarje refuzohet. `PlanInvalidationDetectorTest` krahason planin para e pas bllokimit, rikthen vlefshmërinë pas rihapjes, zbulon varësinë e misionit pasues dhe kontrollon garën për stok ose kapacitet. Testet dallojnë ndryshimet e realizueshme të riskut nga afatet e shkelura dhe verifikojnë që një segment i kaluar s'bllokon pjesën e mbetur. Riprodhoji me `mvn -Dtest=EventProcessorTest,PlanInvalidationDetectorTest test`.
