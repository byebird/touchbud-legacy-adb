# Explain it like I'm five 🧸

[English](#the-little-robot-translator) · [Magyar](#a-kis-robottolmács) · [Technical README](../README.md)

## The little robot translator

Once upon a time, there were little robots that displayed pictures, menus and posters. Some were young, and some were more than ten years old. The old robots still did their jobs very well, but newer computer programs sometimes had trouble speaking their language.

So we built a little translator called **Touchbud Legacy ADB**.

```mermaid
flowchart LR
    A["Computer 💻"] <-->|"Messages"| B["Little translator 🤖"]
    B <-->|"A language the robot understands"| C["Old Android screen"]
```

### The LEGO delivery

Imagine sending a big LEGO castle to an old robot. Its mailbox is tiny, so the translator sends the pieces in small boxes, waiting for the robot to say “Got it!” after each one.

We discovered that our delivery system could make a mistake with the last, partly filled box. We fixed it. Now we can also check whether every piece arrived exactly as it was sent.

### A door with a key

The robot has a locked door. Only someone who already has permission may talk to it. Our translator uses an approved key; it does not break the lock or secretly open the door.

A private network connection can let an authorized computer talk to a distant robot without travelling to it.

### The robot school

Every time we teach our translator something new, an automatic teacher called **CI** checks its homework. But homework isn't enough: we also try the translator with real robots.

As of 11 December 2026:

- An earlier public version passed 11 of 11 physical checks against an Android 13 device.
- The experimental file-transfer fix passed 11 of 11 physical checks on an Android 6 device.
- An authorized connection to an Android 4.4.4 device works using the standard ADB client. The updated Java adapter's full physical test is still pending.

These are results from different builds and devices, not a promise that every Android device works. See the [technical field notes](../FIELD_TESTS.md) and [experimental branch](https://github.com/byebird/touchbud-legacy-adb/tree/experiment/android6-framed-sync) for the details.

### Why does it matter?

A robot shouldn't have to go in the rubbish just because it speaks an older language. If it is still suitable, safe and useful, we can try to help it keep doing its job.

We share our little translator as open-source software so other people can learn from it and improve it too. One goal is to bring these improvements into RemoteDroid after qualification.

**We're teaching today's technology how to talk to yesterday's technology.**

---

## A kis robottolmács

Egyszer volt, hol nem volt, voltak kis robotok, amelyek képeket, étlapokat és plakátokat mutattak. Néhányan fiatalok voltak, mások már tízévesnél is idősebbek. Az öreg robotok még mindig ügyesen dolgoztak, de az új számítógépes programok néha már nem értették a nyelvüket.

Ezért építettünk egy kis tolmácsot, akit **Touchbud Legacy ADB**-nek hívnak.

### A LEGO-vár utazása

Képzeld el, hogy egy nagy LEGO-várat szeretnénk elküldeni egy öreg robotnak. A postaládája nagyon kicsi, ezért a tolmács apró dobozokban küldi a darabokat, és mindig megvárja, amíg a robot azt mondja: „Megkaptam!”

Rájöttünk, hogy a legutolsó, félig megtöltött doboznál hibázhatott a csomagküldő program. Ezt kijavítottuk. Most már azt is ellenőrizhetjük, hogy minden darab pontosan úgy érkezett-e meg, ahogyan elküldtük.

### A kulcsos ajtó

A robot ajtaját kulcs zárja. Csak az beszélgethet vele, akinek erre engedélye van. A tolmács jóváhagyott kulcsot használ, nem töri fel a zárat, és nem nyitja ki titokban az ajtót.

Egy privát hálózati kapcsolat segítségével a jogosult számítógép messziről is elérheti a robotot.

### A robotiskola

Minden alkalommal, amikor új dolgot tanítunk a tolmácsnak, egy CI nevű automatikus tanár ellenőrzi a házi feladatát. De a házi feladat önmagában nem elég: igazi robotokon is kipróbáljuk a programot.

2026. december 11-én:

- Android 13: egy korábbi nyilvános verzió 11-ből 11 fizikai teszten átment.
- Android 6: a kísérleti fájlátviteli javítás 11-ből 11 fizikai teszten átment.
- Android 4.4.4: a hagyományos ADB klienssel az engedélyezett kapcsolat működik; a javított Java adapter teljes fizikai tesztje még hátravan.

Ezek különböző verziókon és készülékeken mért eredmények, nem minden Androidra érvényes garanciák. A részleteket a [technikai tesztjegyzetekben](../FIELD_TESTS.md) és a [kísérleti ágban](https://github.com/byebird/touchbud-legacy-adb/tree/experiment/android6-framed-sync) találod.

### Miért jó ez?

Egy robotot nem kell csak azért kidobni, mert régebbi nyelven beszél. Ha még biztonságosan használható és hasznos, megpróbálhatunk segíteni neki, hogy tovább dolgozhasson.

A kis tolmácsunk nyílt forráskódú, így mások is tanulhatnak belőle, és továbbfejleszthetik. A célunk, hogy a megfelelő tesztek után a RemoteDroidba is beépítsük a javításokat.

**Újra megtanítjuk a mai technológiát arra, hogy beszélgessen a múlttal.**

---

Touchbud / Feedex Ltd. · [Balázs Szaradics MSc.](https://github.com/byebird) · [touchbud.com](https://touchbud.com)

[Back to the technical README](../README.md)
