# Explain it like I'm five 🧸

[English](#the-little-robot-translator) · [Deutsch](#der-kleine-roboter-übersetzer) · [Magyar](#a-kis-robottolmács) · [Technical README](../README.md)

![A friendly little robot carries colorful parcels between a computer and an old Android display.](robot-translator.svg)

[English hardware infographic](kitkat-hardware-en.svg) · [Deutsche Hardware-Infografik](kitkat-hardware-de.svg)

## The little robot translator

Once upon a time, there were little robots that displayed pictures, menus and posters. Some were young, and some were more than ten years old. The old robots still did their jobs very well, but newer computer programs sometimes had trouble speaking their language.

One day, we found some of these robots asleep in dusty garages. Their screens still lit up, their touchscreens still listened to little fingers, and their cameras could still see. They didn't need a new app store just to show a picture! They needed someone who remembered how to speak their language.

So we built a little translator called **Touchbud Legacy ADB**.

At [Touchbud](https://touchbud.com), we help screens show menus, pictures and signs that tell people where to go. We can send them new pictures from far away. Our little translator is part of our effort to help older screens do those jobs too.

```mermaid
flowchart LR
    A["Computer 💻"] <-->|"Messages"| B["Little translator 🤖"]
    B <-->|"A language the robot understands"| C["Old Android screen"]
```

### The building-block delivery

Imagine sending a big castle made of little building blocks to an old robot. Its mailbox is tiny, so the translator sends the pieces in small boxes, waiting for the robot to say “Got it!” after each one.

We discovered that our delivery system could make a mistake with the last, partly filled box. We fixed it. Now we can also check whether every piece arrived exactly as it was sent.

### A door with a key

The robot has a locked door. Only someone who already has permission may talk to it. Our translator uses an approved key; it does not break the lock or secretly open the door.

A private network connection can let an authorized computer talk to a distant robot without travelling to it.

### The robot school

Every time we teach our translator something new, an automatic teacher called **CI** checks its homework. But homework isn't enough: we also try the translator with real robots.

As of 11 December 2026, the latest tested experimental build passed all 27 automatic checks:

- An earlier public version passed 11 of 11 physical checks against an Android 13 device.
- The experimental file-transfer fix passed 11 of 11 physical checks on an Android 6 device.
- Android 4.4.4: **9 out of 9 selected physical checks passed** using the updated desktop Java adapter! The old robot passed with a 1 MiB parcel and then a ten-times-bigger 10 MiB parcel. Every piece came back exactly right, and the empty boxes were tidied away. The 50 MiB parcel hasn't been sent yet because the road to the robot was temporarily closed.

These are results from different builds and devices, not a promise that every Android device works. See the [technical field notes](../FIELD_TESTS.md) and [experimental branch](https://github.com/byebird/touchbud-legacy-adb/tree/experiment/android6-framed-sync) for the details.

### The oldest robot passes its exam!

At first, two people tried talking to the old robot at once, and it went quiet. When one person stopped, the little translator could talk to it again. The robot passed all nine selected checks! The translator learned to use bigger boxes: its 1 MiB delivery check took 78 seconds instead of 129 in the previous run. It even learned to show us how much of the parcel had arrived. The 10 MiB delivery and both return trips took about twelve minutes. Next comes the 50 MiB challenge. We still need more tests to know exactly why the first connection failed.

### Why does it matter?

Imagine the old robots waking up and showing colorful pictures again instead of sitting in the rubbish. Fewer broken hearts, fewer discarded devices, fewer unnecessary purchases. A robot shouldn't have to go in the rubbish just because it speaks an older language. If it is still suitable, safe and useful, we can try to help it keep doing its job.

We share our little translator as open-source software so other people can learn from it and improve it too. One goal is to bring these improvements into RemoteDroid after qualification.

**We're teaching today's technology how to talk to yesterday's technology.**

---

## A kis robottolmács

Egyszer volt, hol nem volt, voltak kis robotok, amelyek képeket, étlapokat és plakátokat mutattak. Néhányan fiatalok voltak, mások már tízévesnél is idősebbek. Az öreg robotok még mindig ügyesen dolgoztak, de az új számítógépes programok néha már nem értették a nyelvüket.

Egy nap poros garázsokban találtunk néhány alvó robotot. A kijelzőjük még világított, az érintőképernyőjük még érezte a kis ujjakat, a kamerájuk pedig még látott. Nem kellett nekik új alkalmazásbolt ahhoz, hogy képeket mutassanak. Csak valaki, aki még értette a nyelvüket.

Ezért építettünk egy kis tolmácsot, akit **Touchbud Legacy ADB**-nek hívnak.

A [Touchbudnál](https://touchbud.com) segítünk a kijelzőknek étlapokat, képeket és útbaigazító táblákat mutatni. Messziről is küldhetünk nekik új képeket. A kis tolmácsunkkal azt szeretnénk, hogy a régebbi kijelzők is tovább végezhessék ezeket a feladatokat.

### Az építőkockavár utazása

Képzeld el, hogy egy apró építőkockákból épített nagy várat szeretnénk elküldeni egy öreg robotnak. A postaládája nagyon kicsi, ezért a tolmács apró dobozokban küldi a darabokat, és mindig megvárja, amíg a robot azt mondja: „Megkaptam!”

Rájöttünk, hogy a legutolsó, félig megtöltött doboznál hibázhatott a csomagküldő program. Ezt kijavítottuk. Most már azt is ellenőrizhetjük, hogy minden darab pontosan úgy érkezett-e meg, ahogyan elküldtük.

### A kulcsos ajtó

A robot ajtaját kulcs zárja. Csak az beszélgethet vele, akinek erre engedélye van. A tolmács jóváhagyott kulcsot használ, nem töri fel a zárat, és nem nyitja ki titokban az ajtót.

Egy privát hálózati kapcsolat segítségével a jogosult számítógép messziről is elérheti a robotot.

### A robotiskola

Minden alkalommal, amikor új dolgot tanítunk a tolmácsnak, egy CI nevű automatikus tanár ellenőrzi a házi feladatát. De a házi feladat önmagában nem elég: igazi robotokon is kipróbáljuk a programot.

2026. december 11-én a legutóbb tesztelt kísérleti verzió mind a 27 automatikus feladaton átment:

- Android 13: egy korábbi nyilvános verzió 11-ből 11 fizikai teszten átment.
- Android 6: a kísérleti fájlátviteli javítás 11-ből 11 fizikai teszten átment.
- Android 4.4.4: **9-ből 9 sikeres teszt** a javított Java adapterrel! Az öreg robot először az 1 MiB-os, majd a tízszer nagyobb, 10 MiB-os csomaggal is átment a vizsgán. Minden darab hibátlanul visszaérkezett, és a dobozokat is elpakoltuk. Az 50 MiB-os csomagot még nem küldtük el, mert átmenetileg nem vezetett működő út a robothoz.

Ezek különböző verziókon és készülékeken mért eredmények, nem minden Androidra érvényes garanciák. A részleteket a [technikai tesztjegyzetekben](../FIELD_TESTS.md) és a [kísérleti ágban](https://github.com/byebird/touchbud-legacy-adb/tree/experiment/android6-framed-sync) találod.

### A legöregebb robot is átment a vizsgán!

Eleinte ketten próbáltak egyszerre beszélni az öreg robottal, és ő elhallgatott. Amikor az egyikük abbahagyta, a kis tolmács újra tudott vele beszélgetni. A robot mind a kilenc kiválasztott feladatot teljesítette! A tolmács megtanult nagyobb dobozokat használni: az 1 MiB-os ellenőrzés 129 helyett 78 másodpercig tartott a következő próbán. Már azt is megmutatja, mennyi csomag érkezett meg. A 10 MiB-os csomag odaútja és két visszaútja körülbelül tizenkét percig tartott. A következő kihívás az 50 MiB. A kezdeti elakadás pontos okához további tesztek kellenek.

### Miért jó ez?

Képzeld el, ahogy a poros robotok felébrednek, és újra színes képeket mutatnak. Kevesebb szemét, kevesebb kidobott eszköz, kevesebb felesleges vásárlás. Egy robotot nem kell csak azért kidobni, mert régebbi nyelven beszél. Ha még biztonságosan használható és hasznos, megpróbálhatunk segíteni neki, hogy tovább dolgozhasson.

A kis tolmácsunk nyílt forráskódú, így mások is tanulhatnak belőle, és továbbfejleszthetik. A célunk, hogy a megfelelő tesztek után a RemoteDroidba is beépítsük a javításokat.

**Újra megtanítjuk a mai technológiát arra, hogy beszélgessen a múlttal.**

---

## Der kleine Roboter-Übersetzer

Es waren einmal kleine Roboter, die Bilder, Speisekarten und Plakate zeigten. Manche waren jung, andere schon über zehn Jahre alt. Die alten Roboter erledigten ihre Arbeit noch gut, aber neue Computerprogramme verstanden ihre Sprache manchmal nicht mehr.

Eines Tages fanden wir einige dieser Roboter schlafend in staubigen Garagen. Ihre Bildschirme leuchteten noch, ihre Touchscreens reagierten auf kleine Finger, und ihre Kameras konnten noch sehen. Um Bilder zu zeigen, brauchten sie keinen neuen App-Store. Sie brauchten jemanden, der ihre Sprache noch verstand.

Deshalb bauten wir einen kleinen Übersetzer namens **Touchbud Legacy ADB**.

Bei [Touchbud](https://touchbud.com) helfen wir Bildschirmen, Speisekarten, Bilder und Wegweiser zu zeigen. Wir können ihnen auch aus der Ferne neue Bilder schicken. Unser kleiner Übersetzer soll dazu beitragen, dass ältere Bildschirme diese Aufgaben weiterhin erledigen können.

### Die Reise der Bausteinburg

Stell dir vor, du möchtest eine große Burg aus kleinen Bausteinen an einen alten Roboter schicken. Sein Briefkasten ist winzig. Der Übersetzer packt die Bausteine in kleine Schachteln und wartet nach jeder Schachtel auf ein „Angekommen!“.

Beim letzten, nur teilweise gefüllten Paket konnte unser Programm einen Fehler machen. Das haben wir korrigiert. Jetzt können wir auch prüfen, ob alle Bausteine genau so angekommen sind, wie wir sie verschickt haben.

### Die Tür mit dem Schlüssel

Nur wer eine Erlaubnis hat, darf mit dem Roboter sprechen. Der Übersetzer benutzt einen genehmigten Schlüssel, statt das Schloss aufzubrechen. Über eine private Netzwerkverbindung kann ein berechtigter Computer auch mit einem weit entfernten Roboter sprechen.

### Die Roboterschule

Bei jeder Änderung prüft ein automatischer Lehrer namens CI die Hausaufgaben. Danach brauchen wir auch Prüfungen mit echten Robotern.

Am 11. Dezember 2026 bestand der zuletzt getestete experimentelle Build alle 27 automatischen Prüfungen:
- Android 4.4.4: **9 von 9 ausgewählten physischen Tests bestanden**, mit einem 1-MiB-Paket und danach einem zehnmal größeren 10-MiB-Paket. Alle Bausteine kamen unversehrt zurück; die Kartons wurden aufgeräumt.
- Android 6.0.1: 11 von 11 physischen Tests mit dem korrigierten experimentellen Tester bestanden.
- Android 13: 11 von 11 physischen Tests mit einem früheren Build bestanden.

Das sind unterschiedliche Geräte und Builds. Das 50-MiB-Paket wurde wegen einer unterbrochenen Netzwerkverbindung noch nicht verschickt. Die eigenständige API-19-App und die neue Version auf modernen Geräten müssen noch weiter geprüft werden.

Zuerst blieb der alte Roboter still, als zwei Programme mit ihm sprechen wollten. Nachdem eines seine Verbindung beendet hatte, funktionierte der Test. Ob die gleichzeitigen Verbindungen wirklich die Ursache waren, muss noch genauer untersucht werden.

### Warum ist das wichtig?

Stell dir vor, wie die verstaubten Roboter aufwachen und wieder bunte Bilder zeigen. Weniger Müll, weniger weggeworfene Geräte, weniger unnötige Einkäufe. Ein alter Roboter muss nicht weggeworfen werden, nur weil er eine ältere Sprache spricht. Wenn er noch sicher und sinnvoll nutzbar ist, möchten wir ihm helfen, weiterzuarbeiten. Unser Übersetzer ist Open Source, damit andere Menschen ihn verstehen und verbessern können. Nach der Qualifikation möchten wir die Verbesserungen auch in RemoteDroid integrieren.

**Wir bringen der heutigen Technologie bei, mit der Technologie von gestern zu sprechen.**

---

Touchbud / Feedex Ltd. · [Balázs Szaradics MSc.](https://github.com/byebird) · [touchbud.com](https://touchbud.com)

[Back to the technical README](../README.md)
