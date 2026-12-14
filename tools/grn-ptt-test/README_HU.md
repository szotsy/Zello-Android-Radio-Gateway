# GRN PTT tesztalkalmazás

Ez egy különálló Android tesztalkalmazás a GRNClient médiagombos PTT-vezérlésének ellenőrzésére.

## Tesztelés

1. Telepítsd és indítsd el a GRNClientet.
2. Csatlakozz egy tesztcsatornához.
3. Indítsd el a GRN PTT tesztalkalmazást.
4. A három médiagomb-típust egyenként próbáld ki: tartsd nyomva a gombot, majd engedd fel.
5. Figyeld a GRNClient adásjelzését, és egy másik klienssel ellenőrizd, hogy valóban elindult és leállt-e az adás.

A tesztalkalmazás az Android `AudioManager.dispatchMediaKeyEvent()` API-ját használja. Az Android az eseményt az aktív médiavezérlőnek továbbítja, ezért nem garantált, hogy a GRNClient kapja meg.

Az alkalmazás nem módosítja a GRNClientet, és nem olvassa annak adás/vétel állapotát. Ez kizárólag a PTT-vezérlés első, célzott próbája.

## APK

A GitHub Actions automatikusan lefordítja az APK-t minden, a tesztágra érkező módosítás után. A kész fájl a workflow futásának **Artifacts** részéből tölthető le.
