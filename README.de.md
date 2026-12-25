# Legacy ADB for Java — Deutsch

[English](README.md) · [Deutsch](README.de.md) · [Magyar](README.hu.md)

![Hardware-Testergebnisse auf Deutsch](docs/kitkat-hardware-de.svg)

**Wir bringen der heutigen Technologie bei, mit der Technologie von gestern zu sprechen.**

Touchbud Legacy ADB ist ein herstellerunabhängiger, quelloffener Java-Kompatibilitätsadapter für autorisierte TCP-ADB-Verbindungen. Er unterstützt die Verwaltung älterer und moderner Android-Smartphones, Tablets, TV-Boxen und eingebetteter Geräte, ohne das Betriebssystem des Zielgeräts auszutauschen oder einen lokalen ADB-Server zu benötigen.

## Die Geschichte hinter dem Projekt — ein zweites Leben für alte Technik

Im Laufe der Jahre habe ich viele Displays, Smartphones, Tablets und Android-Terminals gesehen, die in Garagen und Lagerräumen verstaubten. Beim Einschalten war ich überrascht: Die Bildschirme, Touchscreens und sogar die Kameras funktionierten noch.

Das Problem? Auf ihnen lief Android 4, 5 oder 6. Die Softwarewelt hatte sich weiterentwickelt. Auf vielen Geräten war Google Play nicht mehr nutzbar — aber braucht ein Bildschirm, der lediglich Plakate oder Videos zeigt, überhaupt einen App-Store?

Warum etwas wegwerfen, das noch funktioniert?

Aus dieser Frage entstand **Touchbud Legacy ADB**: eine Brücke zwischen den Geräten von gestern und der Software von heute. Wo die Hardware noch sinnvoll und sicher einsetzbar ist, möchten wir ihr ein zweites Leben geben.

**Weniger Elektroschrott. Weniger unnötige Kosten. Mehr Möglichkeiten.**

Die Sicherheitsgrenzen älterer Betriebssysteme bleiben bestehen; der Adapter liefert keine Betriebssystem-Sicherheitsupdates. Eine verantwortungsvolle Weiternutzung setzt vertrauenswürdige, angemessen eingeschränkte Netzwerke voraus.

— Balázs Szaradics, Gründer von Touchbud

## Woher kommt dieses Projekt?

[Touchbud](https://touchbud.com) entwickelt modulare Digital-Signage-Systeme und interaktive Informationslösungen: von zentral aktualisierten Plakaten und Videos über digitale Speisekarten, Produktkataloge und Leitsysteme bis hin zu Touchscreen-Infopoints. Fernverwaltung, Wartung und zuverlässige Inhaltsübertragung gehören ebenfalls zu unserer Arbeit.

Im Alltag arbeiten wir mit Displays verschiedener Hersteller und Generationen. Legacy ADB entstand aus den technischen Herausforderungen, denen wir dabei begegnet sind. Wo sich vorhandene Hardware noch sicher und sinnvoll nutzen lässt, möchten wir ihre Nutzungsdauer verlängern, statt den Austausch zur Standardlösung zu machen.

Diese Open-Source-Bibliothek ist ein eigenständiger, herstellerunabhängiger Beitrag. Sie erfordert weder ein Touchbud-Abonnement noch ein Benutzerkonto. Seit Dezember 2026 nutzt der RemoteDroid-Geräteverwaltungsagent (ab 0.3.84) die Quellen von 1.0.0 RC1 für seine ADB-Verbindungen und verifizierten Übertragungen; die Teile für fortsetzbare Übertragungen werden dort noch nicht verwendet.

Projekthintergrund: [touchbud.com](https://touchbud.com).

## Hardware-Ergebnisse (11. Dezember 2026)

| Gerät | Ergebnis |
| --- | --- |
| RK3188, Android 4.4.4 / API 19 | 9/9 ausgewählte physische Tests, verifizierte 1- und 10-MiB-Transfers in getrennten Testläufen |
| Allwinner, Android 6.0.1 / API 23 | 11/11 physische Tests, korrigierter experimenteller Build |
| Fire TV Stick 4K Plus, Android 13 | 11/11 physische Tests, früherer Build |

Die Ergebnisse stammen von unterschiedlichen Builds und Geräten. Der 50-MiB-Test auf KitKat konnte wegen fehlender Netzwerk-Erreichbarkeit nicht starten; die vollständige autorisierte Prüfung der eigenständigen API-19-App sowie die moderne Hardware-Regression mit dem exakten neuen Build stehen noch aus. Es handelt sich nicht um eine stabile Veröffentlichung oder eine allgemeine Kompatibilitätsgarantie.

Der experimentelle Build bestand 27/27 automatisierte Tests. Die vollständige 1-MiB-Prüfung dauerte zunächst 129,297 s und mit dem 4096-Byte-Profil 78,082 s (39,6 % kürzer, getrennte Messungen). Die 10-MiB-Prüfung bestand in 725,385 s inklusive SHA-256 und Bereinigung: PUSH 241,859 s, Verifikations-PULL 232,971 s, unabhängiger PULL 249,113 s. Der experimentelle Zweig zeigt nun Live-Fortschritt und Durchsatz an. Eingehende Paketgrößen bestimmt der ADB-Daemon.

## Was wird verbessert?

Fehlende Feature-Angaben älterer ADB-Daemons, klassische Shell, kleine Datenpakete mit Bestätigung, SHA-256-verifizierte Dateiübertragungen, Zeitlimits, Abbruch und Wiederverbindung. Der experimentelle Zweig verbessert außerdem das SYNC-v1-Framing und die Prüfsumme kurzer Pakete.

## Build und Verwendung

Voraussetzungen: JDK 17+ und Maven 3.9+.

```sh
mvn verify
mvn install
```

Die Bibliothek verwendet dadb 1.2.7. Der Release-Kandidat 1.0.0-rc.1 ist seit dem 25. Dezember 2026 auf Maven Central veröffentlicht (`io.github.byebird:legacy-adb:1.0.0-rc.1`). Verwende ausschließlich eigene oder ausdrücklich autorisierte Geräte, ein vertrauenswürdiges Netzwerk und bereits genehmigte ADB-Schlüssel. ADB-Ports dürfen nicht direkt dem öffentlichen Internet ausgesetzt werden.

## Weitere Dokumentation

- [Der kleine Roboter-Übersetzer – Bildergeschichte](docs/ELI5.md#der-kleine-roboter-übersetzer)
- [Vollständige englische technische Dokumentation und API-Beispiele](README.md)
- [Hardware-Testnachweise](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md)
- [Release-Checkliste](RELEASE_CHECKLIST.md)
- [Experimenteller Android-Tester](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview) – ältere Vorschau-APKs, nicht der aktuelle experimentelle Build.

Apache License 2.0 · [LICENSE](LICENSE) · [NOTICE](NOTICE)

Touchbud / Feedex Ltd. · Balázs Szaradics MSc. · [touchbud.com](https://touchbud.com)

[Instabile Netzwerke – experimentelle APIs und Entwicklungsplan](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/docs/UNSTABLE_NETWORKS.md) – adaptive Fristen, Wiederverbindung, Messung und qualifizierte Paketprofile; ein experimenteller Koordinator und JVM-Referenzendpunkt für fortsetzbare Übertragungen sind implementiert; Android/RemoteDroid-Integration und Hardware-Qualifikation stehen noch aus.

## Emulator-Qualifikation — 12. Dezember 2026

[CI-Lauf #13](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868): **21/21 verfügbare native ADB-Zielprofile** (API 15–19 und 21–36) sowie **17/17 APK-Builds und lokale Fortsetzungstests** mit simulierter Unterbrechung (API 19 und 21–36) bestanden. API 22 bestand nach erneutem Start wegen Maven HTTP 429. Für API 14, 20 und 37 fehlte ein passendes Emulator-Image. Windows- und Linux-Regressionstests bestanden. API 15–18 wurden nur als ADB-Ziele getestet; die Host-App benötigt API 19+. Reale Netzwerkunterbrechungen, Hardware-Regression mit dem exakten Kandidaten und [Freigabekriterien](RELEASE_CHECKLIST.md) bleiben offen.


**Versionsstatus:** 1.0.0 RC1 (Release Candidate, noch keine stabile Veröffentlichung). [Versionshinweise](docs/RELEASE_1.0.0_RC1.md). Die älteren 0.1.0-APK-Downloads bleiben unverändert.
