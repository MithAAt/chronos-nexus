# Anijet, misionet dhe ngjarjet

Kjo fazë plotëson modelimin e K2 së bashku me [planetët, kolonitë, stacionet dhe burimet](resource-model.md) dhe modelin e rrugëve në README. Të gjitha kohët absolute janë orë të plota jonegative nga fillimi i skenarit.

| Modeli | Fushat, njësitë dhe kufizimet |
| --- | --- |
| `Spacecraft` | ID tekstuale jo bosh, vendndodhje në graf, kapacitet ngarkese në njësi të plota dhe karburant aktual e maksimal në njësi karburanti. Ngarkesa dhe karburanti janë jonegative. Karburanti aktual mund të arrijë kapacitetin maksimal. |
| Performanca e anijes | Shpejtësi pozitive në njësi distance/orë, besueshmëri në [0, 1] dhe kosto operative jonegative në njësi kostoje/orë. Fushat dhjetore janë të fundme. |
| Disponueshmëria e anijes | `availableFromHour` është ora më e hershme e përdorimit. `isAvailableAt(hour)` kërkon që anija të jetë operative dhe ora e kërkuar të jetë në ose pas atij kufiri. |
| `Mission` | ID tekstuale jo bosh, lloj (`RESUPPLY`, `EMERGENCY`, `EXPLORATION`), origjinë e destinacion në graf, tipi i burimit dhe sasia e ngarkesës në njësi të plota. Sasia dhe prioriteti janë jonegative. Prioritet më i lartë nënkupton përparësi më të madhe. |
| Afati, rëndësia dhe statusi | `deadlineHour` është ora më e vonshme e përfundimit. Rëndësia është e fundme në [0, 1]. Statuset modelojnë misionin në pritje, të planifikuar, në zhvillim, të përfunduar, të dështuar ose të anuluar. |
| `Mission.Requirements` | Shpejtësia minimale në njësi distance/orë, besueshmëria minimale në [0, 1] dhe karburanti minimal në nisje. Vlerat janë të fundme e jonegative. Sasia e ngarkesës përcakton kapacitetin minimal të nevojshëm. |
| `Event` | Ora, shkalla e rëndesës e fundme në [0, 1] dhe një ndryshim i tipizuar. Varianti i `Change` përcakton llojin e ngjarjes, entitetin dhe parametrat e saj. |

ID-të identifikojnë anijet dhe misionet brenda skenarit, me dallim të shkronjave të mëdha e të vogla. Konstruktori kontrollon formatin. Regjistri i skenarit përcakton unikësinë dhe zgjidh referencat. Vendndodhjet përdorin nyjet `Planet` të grafit. Ngjarjet e rrugëve përdorin ID-të numerike pozitive të po atij grafi. Ngjarjet lexohen sipas orës. Kur dy ngjarje kanë të njëjtën orë, rendin e përcakton lista e skenarit.

| Varianti i ngjarjes | Referenca dhe parametri |
| --- | --- |
| `RouteAvailabilityChanged`, `RouteRiskChanged` | ID e rrugës dhe disponueshmëria ose risku i ri në [0, 1]. |
| `SpacecraftAvailabilityChanged` | ID e anijes, gjendja operative dhe ora e re e disponueshmërisë. |
| `ResourceInventoryChanged` | Vendndodhja, lloji i pronarit dhe tipi i burimit identifikojnë inventarin. Parametri është gjendja zëvendësuese e validuar. Kjo referencë nënkupton një pronar të secilit lloj për vendndodhje në skenarin që zbaton ngjarjet. |
| `MissionRequested`, `MissionStatusChanged` | Mision i ri, ose ID e misionit dhe statusi i ri. |
| `ColonyDiscovered`, `PopulationChanged` | Koloni e re, ose planet dhe popullsi e re jonegative. |

Modelet ruajnë hyrje të validuara. Zbatimi i ngjarjeve, zbulimi i vendimeve të pavlefshme, kalimet e lejuara mes statuseve dhe caktimi i anijeve trajtohen në fazat e K6 dhe K8–K10.

## Evidenca e integruar

`SyntheticMissionScenario` zgjeron skenarin e burimeve. Një anije në Aster merr një mision ushqimor për koloninë Orion, përmes stacionit të tranzitit. Lista përmban kërkesën për mision, bllokimin e segmentit të zgjedhur, ndryshimin e stokut të kolonisë, ndryshimin e disponueshmërisë së anijes dhe statusin e misionit. `MissionModelTest` zgjidh referencat te të tetë entitetet dhe teston hyrjet e vlefshme, kufijtë dhe hyrjet e pavlefshme. Riprodho provën me `mvn -Dtest=MissionModelTest test`.
