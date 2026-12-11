# Legacy ADB for Java — Deutsch

[English](README.md) · [Deutsch](README.de.md) · [Magyar](README.hu.md)

![Hardware-Testergebnisse auf Englisch](docs/kitkat-hardware-en.svg)

**Wir bringen der heutigen Technologie bei, mit der Technologie von gestern zu sprechen.**

Touchbud Legacy ADB ist ein herstellerunabhängiger, quelloffener Java-Kompatibilitätsadapter für autorisierte TCP-ADB-Verbindungen. Er unterstützt die Verwaltung älterer und moderner Android-Smartphones, Tablets, TV-Boxen und eingebetteter Geräte, ohne das Betriebssystem des Zielgeräts auszutauschen oder einen lokalen ADB-Server zu benötigen.

## Hardware-Ergebnisse (11. Dezember 2026)

| Gerät | Ergebnis |
| --- | --- |
| RK3188, Android 4.4.4 / API 19 | 9/9 ausgewählte physische Tests, verifizierter 1-MiB-Transfer |
| Allwinner, Android 6.0.1 / API 23 | 11/11 physische Tests, korrigierter experimenteller Build |
| Fire TV Stick 4K Plus, Android 13 | 11/11 physische Tests, früherer Build |

Die Ergebnisse stammen von unterschiedlichen Builds und Geräten. Die 10-/50-MiB-Transfers auf KitKat, die vollständige autorisierte Prüfung der eigenständigen API-19-App sowie die moderne Hardware-Regression mit dem exakten neuen Build stehen noch aus. Es handelt sich nicht um eine stabile Veröffentlichung oder eine allgemeine Kompatibilitätsgarantie.

## Was wird verbessert?

Fehlende Feature-Angaben älterer ADB-Daemons, klassische Shell, kleine Datenpakete mit Bestätigung, SHA-256-verifizierte Dateiübertragungen, Zeitlimits, Abbruch und Wiederverbindung. Der experimentelle Zweig verbessert außerdem das SYNC-v1-Framing und die Prüfsumme kurzer Pakete.

## Build und Verwendung

Voraussetzungen: JDK 17+ und Maven 3.9+.

```sh
mvn verify
mvn install
```

Die Bibliothek verwendet dadb 1.2.7. Der Entwicklungs-Snapshot ist nicht auf Maven Central veröffentlicht. Verwende ausschließlich eigene oder ausdrücklich autorisierte Geräte, ein vertrauenswürdiges Netzwerk und bereits genehmigte ADB-Schlüssel. ADB-Ports dürfen nicht direkt dem öffentlichen Internet ausgesetzt werden.

## Weitere Dokumentation

- [Der kleine Roboter-Übersetzer – Bildergeschichte](docs/ELI5.md#der-kleine-roboter-übersetzer)
- [Vollständige englische technische Dokumentation und API-Beispiele](README.md)
- [Hardware-Testnachweise](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md)
- [Release-Checkliste](RELEASE_CHECKLIST.md)
- [Experimenteller Android-Tester](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview) – ältere Vorschau-APKs, nicht der aktuelle experimentelle Build.

Apache License 2.0 · [LICENSE](LICENSE) · [NOTICE](NOTICE)

Touchbud / Feedex Ltd. · Balázs Szaradics MSc. · [touchbud.com](https://touchbud.com)
