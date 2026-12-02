# Chronos Nexus

Projekt individual për lëndën Dizajni dhe Analiza e Algoritmeve. Programi ekzekutohet në konsolë me Java 21.

## Versioni i parë

Programi krijon një graf me 5 planetë dhe 7 rrugë të orientuara. Çdo planet ka një listë me rrugët që dalin prej tij. Një rresht si `Aster -> Borealis (4)` tregon një rrugë nga Aster në Borealis me distancë 4 njësi. Elara shfaqet me listë bosh, sepse në shembull ka vetëm rrugë që hyjnë në të.

`GalaxyGraph` përdor një `LinkedHashMap` që lidh çdo planet me listën e rrugëve dalëse dhe ruan rendin e shtimit të planetëve. `Planet` dhe `Route` janë tipe `record`, ndaj Java krijon metodat e leximit si `name()` dhe `distance()`.

## Ekzekutimi në IntelliJ IDEA

1. Zgjidh **File → Open** dhe hap dosjen e projektit që përmban `pom.xml`, ose hap vetë `pom.xml` si projekt.
2. Te **File → Project Structure → Project**, cakto **Project SDK** në JDK 21.
3. Hap `src/main/java/chronosnexus/Main.java` dhe kliko trekëndëshin e gjelbër pranë metodës `main`. Zgjidh **Run 'Main.main()'**.
4. Në panelin **Run**, kontrollo pesë rreshtat me emrat e planetëve dhe shtatë rreshtat me shigjetën `->`.

## Fazat e ardhshme

Plani është paraprak dhe bazohet te temat e përmendura në përshkrimin e projektit. Fajlli `Projektki_kerkesat(1).txt` mungon në dosje. Kur të shtohet, fazat dhe algoritmet konkrete duhen krahasuar me kërkesat zyrtare.

| Faza | Çfarë ndërtohet | Si verifikohet |
| --- | --- | --- |
| Algoritmet | Zbatohen algoritmet e kërkuara nga detyra, një nga një, mbi grafin e galaktikës. | Krahasoj rezultatet me llogaritje me dorë në grafe të vogla dhe provoj raste me destinacion të paarritshëm kur algoritmi punon me rrugë. |
| Kontributi individual | Përcaktoj dhe zbatoj kontributin tim individual sipas kërkesës zyrtare dhe dokumentoj vendimet e zbatimit. | Përgatis një skenar demonstrimi me hyrje dhe rezultat të pritshëm që mund ta riprodhoj dhe ta shpjegoj. |
| Simulimi | Ndërtoj një simulim që zbaton ngjarjet sipas një skenari dhe shfaq gjendjen pas çdo hapi. | Ndjek me dorë një skenar të shkurtër dhe krahasoj rendin e ngjarjeve dhe gjendjen pas secilës me daljen e programit. |
| Riplanifikimi | Përditësoj planin kur ndryshon një rrugë, për shembull kur bëhet e pakalueshme. | Provoj një rast me rrugë alternative dhe një rast ku destinacioni bëhet i paarritshëm. |
| Eksperimentet | Përgatis grafe me madhësi dhe dendësi të ndryshme dhe regjistroj hyrjet, rezultatet dhe kohët. | Përsëris matjet me të njëjtat hyrje dhe të njëjtin konfigurim dhe kontrolloj sa ndryshojnë kohët mes përsëritjeve. |
| Analiza e kompleksitetit | Arsyetoj kohën dhe hapësirën e nevojshme në varësi të numrit të planetëve V dhe rrugëve E. | Kontrolloj analizën kundrejt operacioneve në kod dhe krahasoj prirjen teorike me matjet për madhësi të ndryshme. |
