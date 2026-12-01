# Zadania Gracza - mod Fabric 1.21.11

Zadania dla gracza z panelem postepu po prawej stronie ekranu (pasek postepu, licznik, nagrody).

## Budowanie
Najprosciej przez GitHub Actions (patrz instrukcja w rozmowie): wrzuc zawartosc tego folderu
do repozytorium, a w zakladce Actions pobierz artefakt `zadania-gracza` (zip z plikiem .jar).

Lokalnie: JDK 21 + Gradle 9.2.1 -> `gradle build` -> build/libs/zadania-gracza-1.0.0.jar

## Instalacja
Wymagane: Fabric Loader 0.18.1+ i Fabric API dla 1.21.11.
Wrzuc .jar do folderu mods/ (na serwerze i u graczy, ktorzy maja widziec panel).
Gracze bez moda moga wejsc na serwer, ale nie zobacza panelu.

## Uzycie
/zadania      - lista zadan w czacie
/zadaniahud   - wlacz/wylacz panel (po stronie klienta)

Konfiguracja zadan: config/zadania.json (powstaje przy pierwszym starcie).
Typy zadan: BREAK (niszczenie blokow), KILL (zabijanie mobow); cele jako "minecraft:stone" itd.
Postep zapisuje sie w folderze swiata: zadania_postep.json
