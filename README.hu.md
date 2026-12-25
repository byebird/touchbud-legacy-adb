# Legacy ADB for Java — magyarul

[English](README.md) · [Deutsch](README.de.md) · [Magyar](README.hu.md)

![Hardverteszt eredményei angolul](docs/kitkat-hardware-en.svg)

**A mai technológiát újra megtanítjuk arra, hogy beszélgessen a múlttal.**

A Touchbud Legacy ADB egy nyílt forráskódú, gyártófüggetlen Java-kompatibilitási adapter engedélyezett TCP ADB-kapcsolatokhoz. Régi és modern Android-telefonok, tabletek, TV-boxok és beágyazott eszközök kezelését támogatja, a célkészülék operációs rendszerének cseréje és helyi ADB-szerver nélkül.

## A projekt története — adjunk új életet a régi technológiának

Az évek során rengeteg kijelzőt, telefont, tabletet és androidos totemet láttam garázsokban és raktárakban porosodni. Amikor bekapcsoltam őket, meglepett, hogy még mindig működött a kijelző, az érintőképernyő, sőt a kamera is.

A problémájuk? Android 4, 5 vagy 6 futott rajtuk. A szoftverek világa továbblépett. Sok készüléken már a Google Play sem volt használható — de vajon szüksége van rá egy kijelzőnek, amely csak plakátokat és videókat játszik le?

Miért dobjunk ki valamit, ami még működik?

Ebből a gondolatból született a **Touchbud Legacy ADB**: híd a tegnap eszközei és a ma szoftverei között. Adjunk új életet azoknak a készülékeknek, amelyek még biztonságosan és hasznosan üzemeltethetők.

**Kevesebb elektronikai hulladék. Kevesebb felesleges költség. Több lehetőség.**

A régi operációs rendszerek biztonsági korlátai megmaradnak; az adapter nem biztosít rendszerfrissítést. Az eszközöket megbízható, megfelelően korlátozott hálózaton használjuk újra.

— Balázs Szaradics, a Touchbud alapítója

## Mivel foglalkozunk a Touchbudnál?

A [Touchbud](https://touchbud.com) moduláris digitális kijelzőrendszereket és interaktív információs megoldásokat fejleszt. A távolról frissíthető plakátoktól és videóktól a digitális étlapokon, termékkatalógusokon és útbaigazító rendszereken át az érintőképernyős információs pontokig. Munkánk része az eszközök távoli kezelése, karbantartása és a tartalmak megbízható továbbítása is.

A mindennapi munkánk során különböző gyártók eltérő korú kijelzőivel találkozunk. A Legacy ADB az eközben felmerült műszaki problémákból született. Célunk, hogy a még biztonságosan használható, megfelelő hardver hosszabb ideig maradhasson szolgálatban, és ne az eszközcsere legyen az első megoldás.

A nyílt forráskódú könyvtár önálló, gyártófüggetlen hozzájárulás. Nem igényel Touchbud-előfizetést vagy fiókot. 2026 decembere óta a RemoteDroid eszközkezelő ügynök (0.3.84-től) az 1.0.0 RC1 forráskódját használja ADB-kapcsolataihoz és ellenőrzött fájlátviteleihez; a folytatható átvitel részeit ott még nem használja.

A projekt háttere: [touchbud.com](https://touchbud.com).

## Hardveres eredmények (2026. december 11.)

| Eszköz | Eredmény |
| --- | --- |
| RK3188, Android 4.4.4 / API 19 | 9/9 kiválasztott fizikai teszt, 1 és 10 MiB ellenőrzött átvitel külön tesztekben |
| Allwinner, Android 6.0.1 / API 23 | 11/11 fizikai teszt, kísérleti javított build |
| Fire TV Stick 4K Plus, Android 13 | 11/11 fizikai teszt, korábbi build |

A tesztek eltérő verziókon és eszközökön futottak. Az 50 MiB-os KitKat-teszt hálózati elérési hiba miatt nem indult el; az API 19-en futó önálló alkalmazás teljes hitelesített tesztje és a pontos új build modern hardveres regressziója még hátravan. A jelenlegi kísérleti eredmények nem jelentenek stabil kiadást vagy általános kompatibilitási garanciát.

A kísérleti verzió 27/27 automatikus teszten átment. Az 1 MiB-os teljes ellenőrzés 129,297 mp-ről 78,082 mp-re rövidült (39,6%, két külön mérés). A 10 MiB-os teszt 725,385 mp alatt teljesült, a SHA-256 és takarítás is sikerült. A PUSH 241,859 mp, az ellenőrző visszaolvasás 232,971 mp, a független PULL 249,113 mp volt. A kísérleti ág élő százalékot és sebességet is jelez. A beérkező csomagméretet az ADB-démon határozza meg.

## Mit old meg?

A régi ADB-démonok hiányzó feature-mezőinek kezelése, klasszikus shell, kis adatcsomagok és visszaigazolások, fájlátvitel ellenőrzése SHA-256-tal, megszakítás, időkorlát és újracsatlakozás. A kísérleti ág a SYNC v1 keretezést és a rövid csomagok ellenőrzőösszegét is javítja.

## Fordítás és használat

JDK 17+ és Maven 3.9+ szükséges.

```sh
mvn verify
mvn install
```

A könyvtár a dadb 1.2.7 verziójára épül. Az 1.0.0-rc.1 kiadásjelölt 2026. december 25. óta elérhető a Maven Centralon (`io.github.byebird:legacy-adb:1.0.0-rc.1`). Csak saját vagy kifejezetten engedélyezett készüléken, megbízható hálózaton használd, meglévő jóváhagyott ADB-kulccsal. Soha ne tedd az ADB-portot közvetlenül elérhetővé a nyilvános interneten.

## További dokumentáció

- [A kis robottolmács – képes mese](docs/ELI5.md#a-kis-robottolmács)
- [Teljes angol műszaki dokumentáció és API-példák](README.md)
- [Hardveres bizonyítékok](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md)
- [Kiadási ellenőrzőlista](RELEASE_CHECKLIST.md)
- [Kísérleti Android tesztelő](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview) – régebbi előnézeti APK, nem a legújabb kísérleti build.

Apache License 2.0 · [LICENSE](LICENSE) · [NOTICE](NOTICE)

Touchbud / Feedex Ltd. · Balázs Szaradics MSc. · [touchbud.com](https://touchbud.com)

[Instabil hálózatok kezelése – kísérleti API-k és fejlesztési terv](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/docs/UNSTABLE_NETWORKS.md) – adaptív határidő, újracsatlakozás, hálózatmérés és bevizsgált csomagprofil; a folytatható feltöltés kísérleti vezérlőrétege és JVM referencia-végpontja elkészült; az Android/RemoteDroid integráció és a fizikai tesztelés hátravan.

## Emulátoros tesztelés — 2026. december 12.

[A #13-as CI-futás](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868) eredménye: **21/21 elérhető natív ADB-célprofil** (API 15–19 és 21–36), valamint **17/17 APK-build és helyi, szimulált megszakítás utáni folytatási teszt** (API 19 és 21–36) sikeres. Az API 22 a Maven HTTP 429 utáni újrafuttatáson átment. Az API 14, 20 és 37 szinthez nem volt megfelelő emulátor. A Windows/Linux regresszió sikeres. Az API 15–18 csak ADB-célként tesztelt; a tesztelő alkalmazás API 19-től fut. Valódi hálózati megszakítással végzett folytatási teszt, a pontos kiadás fizikai regressziója és a [kiadási feltételek](RELEASE_CHECKLIST.md) még hátravannak.


**Verzió:** 1.0.0 RC1 (kiadásra jelölt verzió, még nem stabil kiadás). [Kiadási jegyzetek](docs/RELEASE_1.0.0_RC1.md). A korábbi 0.1.0 APK-letöltések változatlanok.
