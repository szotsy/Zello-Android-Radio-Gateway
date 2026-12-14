# GRN fizikai PTT-gombfigyelő

Ez az alkalmazás nem szintetikus médiagomb-eseményeket küld. Android kisegítő szolgáltatáson keresztül naplózza a valódi fizikai gombeseményeket, miközben az eseményt továbbengedi az előtérben futó alkalmazásnak.

## Használat

1. Telepítsd az APK-t.
2. Nyisd meg, majd válaszd a **Kisegítő lehetőség engedélyezése** gombot.
3. Az Android beállításaiban engedélyezd a **GRN fizikai gombfigyelő** szolgáltatást.
4. Indítsd el a GRNClientet, csatlakozz egy tesztcsatornához, és hagyd előtérben.
5. Nyomd meg a vizsgálni kívánt fizikai hangerő-, PTT- vagy Bluetooth-gombot.
6. Válts vissza a tesztalkalmazásra, majd frissítsd a naplót.

A naplóban a DOWN a lenyomás, az UP a felengedés. A keyCode mező megmutatja, milyen Android-gombkódot látott a rendszer.

## Fontos

- A szolgáltatás false értékkel engedi tovább a billentyűeseményt, tehát nem nyeli el azt.
- A naplózás önmagában nem bizonyítja, hogy a GRNClient feldolgozta az eseményt; a GRNClient adásjelzését is ellenőrizni kell.
- Androidon a hangerőgombokat a rendszer is kezelheti, ezért a tényleges továbbítás eszköz- és rendszerfüggő.
- A kisegítő szolgáltatás csak a teszt idejére legyen engedélyezve; a vizsgálat után kikapcsolható.

A diagnosztikai APK külön tesztágon készül; a Gateway főágát nem módosítja.
