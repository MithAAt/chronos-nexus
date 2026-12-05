# Planifikimi bazë i itinerarit

## Qëllimi dhe kontrata

`RoutePlanner.shortestRoute` gjen itinerarin me distancën totale më të vogël në një graf të orientuar. Dijkstra përshtatet sepse distancat janë jonegative. Ai kontribuon në K3 dhe është një teknikë për K13. Analiza e mëposhtme jep evidencë për K15.

Për dy planetë të regjistruar, rezultati është një itinerar ose `Optional.empty()` kur destinacioni është i paarritshëm. Një planet me veten ka itinerar bosh me kosto zero. Planetët e panjohur refuzohen. Në barazim mund të kthehet cilido itinerar me distancën minimale. Rrugët e bllokuara anashkalohen. Distanca totale ruhet si `long`.

Itinerari ruan segmentet në rend, me ID-të lokale të grafit dhe vlerat që kishin kur u llogarit. Një bllokim i mëvonshëm verifikohet me `getRoute(id).available()` ose duke kërkuar një itinerar të ri. Grafi përdoret nga një rrjedhë ekzekutimi. Për këtë fazë, objektivi është distanca. Karburanti, koha, risku dhe besueshmëria trajtohen në fazën me disa objektiva.

## Pseudokodi

```text
dist[origin] = 0
push (origin, 0) into the min-priority queue
while the queue is not empty:
    remove (planet, distance) with the smallest distance
    skip the entry if its distance differs from dist[planet]
    if planet is the destination:
        follow predecessor segments backward and reverse them
        return the segments and distance
    for each available outgoing segment:
        candidate = distance + segment.distance
        if the target has no known distance or candidate improves it:
            update dist and store this identified segment as predecessor
            push (target, candidate)
return empty
```

## Korrektësia dhe strukturat

Radha me përparësi zgjedh distancën më të vogël të njohur. Kur hiqet një hyrje aktuale, një rrugë përmes një planeti ende të papërpunuar nuk mund ta ulë atë distancë, sepse skajet janë jonegative. Prandaj ndalimi kur hiqet destinacioni ruan optimumin. Ruajtja e segmentit me ID lejon rindërtimin edhe në prani të rrugëve paralele. Përditësimi vetëm kur kostoja ulet shmang zinxhirët e paraardhësve të shkaktuar nga barazimet në cikle me kosto zero.

`PriorityQueue` mban kandidatët. Dy `HashMap` mbajnë distancat dhe paraardhësit. Lista e fqinjësisë ruan çdo rrugë me ID dhe API-ja e mëparshme ofron një pamje vetëm me vlerat e rrugëve.

Për `V` planetë dhe `E` rrugë, rasti më i mirë është O(1) me kërkim të pritshëm në hartë kur origjina është destinacioni. Rasti më i keq në numrin e operacioneve të grafit dhe të radhës është O(V + E log(E + 1)), duke marrë kërkim mesatar O(1) në `HashMap`. Radha mund të mbajë hyrje të vjetra dhe hapësira ndihmëse është O(V + E). Me ndalim të hershëm, puna faktike varet nga sa planetë përpunohen dhe sa skaje kontrollohen deri te destinacioni.

## Evidenca

`RoutePlannerTest` kontrollon një kosto të llogaritur me dorë, drejtimin, rrugët paralele, bllokimin dhe riaktivizimin, planetët e panjohur, ciklet me peshë zero dhe distancat përtej kufirit të `int`. Krahasimi i riprodhueshëm me Floyd–Warshall kontrollon 30 grafe sintetike me pesë planetë dhe 12 skaje, me seed `42021`. Për secilin graf kontrollohen 25 çifte, gjithsej 750 kërkesa, dhe për itineraret e gjetura verifikohen ID-të, orientimi, disponueshmëria dhe kostoja. Krahasimi mat korrektësinë. Matjet e kohës e kujtesës kundrejt një baze mbeten pjesë e K3 dhe K16.
