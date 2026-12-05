# Planetët, kolonitë, stacionet dhe burimet

Kjo fazë mbulon katër nga entitetet e K2 dhe përgatit të dhënat për K5 dhe K11. Modeli i rrugëve është integruar më herët. Anijet, misionet dhe ngjarjet trajtohen në fazën pasuese.

| Modeli | Fushat dhe kufizimet |
| --- | --- |
| `Planet` | Emër jo bosh, popullsi jonegative si numër banorësh, inventar sipas burimit, nivel teknologjie, mbrojtje dhe rëndësi strategjike në intervalin e mbyllur [0, 1], si dhe pozicioni. |
| `GalaxyPosition` | Koordinata `x`, `y`, `z` të fundme në njësi distance të modelit. Koordinatat mund të jenë negative. Peshat e deklaruara të rrugëve përcaktojnë distancën për planifikim. |
| `Colony` | Vendndodhje e detyrueshme në graf, popullsi jonegative dhe inventar i veçantë. |
| `SpaceStation` | Vendndodhje e detyrueshme në graf dhe inventar i veçantë. |
| `ResourceType` | Ushqim, ujë, energji, karburant, barna, minerale të rralla dhe materiale ndërtimi. |
| `ResourceInventory` | Stoku dhe kapaciteti në njësi të burimit. Prodhimi dhe konsumi në njësi të të njëjtit burim në ditë. Katër vlerat janë `long` jonegative dhe stoku mund të arrijë deri në kapacitet. Rëndësia lokale është `double` i fundëm në [0, 1]. |

Kapaciteti mbahet për secilin burim. Një tip që mungon në hartë është i pakonfiguruar për atë entitet. Hartat kopjohen në ndërtim dhe përmbajnë vlera të pandryshueshme. Shtimi i stokut dhe zbatimi i ritmeve i përkasin alokimit dhe trajtimit të ngjarjeve.

Emri është identiteti i nyjës brenda grafit dhe krahasohet me dallim të shkronjave të mëdha e të vogla. Kur disa objekte kanë të njëjtin emër, grafi mban objektin e regjistruar të parin. Konstruktori `Planet(name)` ruan përdorimin ekzistues dhe jep atribute zero, inventar bosh dhe koordinata (0, 0, 0). Për të dhëna reale të modelit përdor konstruktorin e plotë.

Kolonia dhe stacioni mbajnë një referencë `Planet` si nyjë për rrugët. Kjo lejon një nyjë të veçantë për një stacion ose koloni, ose një vendndodhje të përbashkët me një planet. Kur vendndodhja ndahet, secili entitet mban inventarin e vet. Skenari regjistron vendndodhjet në graf përmes rrugëve ose `addPlanet`. Tipat dhe kontratat e `Route`, `GalaxyGraph` dhe `RoutePlanner` mbeten të njëjta.

## Evidenca sintetike

`SyntheticResourceScenario` përmban Aster me prodhim ushqimi më të lartë se konsumi, një koloni me deficit dhe një stacion tranziti me karburant. Në `ResourceModelTest`, planifikuesi i distancës zgjedh kalimin përmes stacionit me gjatësi 5, ndërsa profili kohor zgjedh rrugën direkte me gjatësi 9 dhe kohë 1 orë. Testet verifikojnë gjithashtu identitetin sipas emrit, kopjimin e inventarëve dhe refuzimin e hyrjeve të pavlefshme. Riprodhoji me `mvn -Dtest=ResourceModelTest test`.
