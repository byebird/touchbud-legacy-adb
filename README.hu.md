# Legacy ADB for Java — magyarul

[English](README.md) · [Deutsch](README.de.md) · [Magyar](README.hu.md)

![Hardverteszt eredményei angolul](docs/kitkat-hardware-en.svg)

**A mai technológiát újra megtanítjuk arra, hogy beszélgessen a múlttal.**

A Touchbud Legacy ADB egy nyílt forráskódú, gyártófüggetlen Java-kompatibilitási adapter engedélyezett TCP ADB-kapcsolatokhoz. Régi és modern Android-telefonok, tabletek, TV-boxok és beágyazott eszközök kezelését támogatja, a célkészülék operációs rendszerének cseréje és helyi ADB-szerver nélkül.

## Hardveres eredmények (2026. december 11.)

| Eszköz | Eredmény |
| --- | --- |
| RK3188, Android 4.4.4 / API 19 | 9/9 kiválasztott fizikai teszt, 1 MiB ellenőrzött átvitel |
| Allwinner, Android 6.0.1 / API 23 | 11/11 fizikai teszt, kísérleti javított build |
| Fire TV Stick 4K Plus, Android 13 | 11/11 fizikai teszt, korábbi build |

A tesztek eltérő verziókon és eszközökön futottak. A 10/50 MiB-os KitKat-átvitel, az API 19-en futó önálló alkalmazás teljes hitelesített tesztje és a pontos új build modern hardveres regressziója még hátravan. A jelenlegi kísérleti eredmények nem jelentenek stabil kiadást vagy általános kompatibilitási garanciát.

## Mit old meg?

A régi ADB-démonok hiányzó feature-mezőinek kezelése, klasszikus shell, kis adatcsomagok és visszaigazolások, fájlátvitel ellenőrzése SHA-256-tal, megszakítás, időkorlát és újracsatlakozás. A kísérleti ág a SYNC v1 keretezést és a rövid csomagok ellenőrzőösszegét is javítja.

## Fordítás és használat

JDK 17+ és Maven 3.9+ szükséges.

```sh
mvn verify
mvn install
```

A könyvtár a dadb 1.2.7 verziójára épül. A fejlesztői snapshot nincs a Maven Centralon. Csak saját vagy kifejezetten engedélyezett készüléken, megbízható hálózaton használd, meglévő jóváhagyott ADB-kulccsal. Soha ne tedd az ADB-portot közvetlenül elérhetővé a nyilvános interneten.

## További dokumentáció

- [A kis robottolmács – képes mese](docs/ELI5.md#a-kis-robottolmács)
- [Teljes angol műszaki dokumentáció és API-példák](README.md)
- [Hardveres bizonyítékok](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md)
- [Kiadási ellenőrzőlista](RELEASE_CHECKLIST.md)
- [Kísérleti Android tesztelő](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview) – régebbi előnézeti APK, nem a legújabb kísérleti build.

Apache License 2.0 · [LICENSE](LICENSE) · [NOTICE](NOTICE)

Touchbud / Feedex Ltd. · Balázs Szaradics MSc. · [touchbud.com](https://touchbud.com)
