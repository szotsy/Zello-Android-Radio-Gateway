> # 🌐 FELHASZNÁLÓI WEBOLDAL
> **Az Orfeusz Gateway hivatalos weboldala:** [szotsy.github.io/Zello-Android-Radio-Gateway](https://szotsy.github.io/Zello-Android-Radio-Gateway/)
>
> **Letöltés, telepítési útmutató és felhasználói dokumentáció egy helyen.**
> [**➡️ WEBOLDAL MEGNYITÁSA**](https://szotsy.github.io/Zello-Android-Radio-Gateway/)

---

# Orfeusz Gateway

> **Fejlesztés:** Az Orfeusz Gateway-t önállóan fejlesztem és tartom karban.

![Orfeusz Gateway – Android, Zello és rádió](images/Orfeuszbanner.png)

Androidos, kétirányú Zello–rádió kapuállomás. **Már CH914x Bluetooth BLE–UART adapterrel is használható – USB-kábel és OTG kapcsolat nélkül.**

> **ÜZEMELTETÉSI ALAPFELTÉTEL:** az Orfeusz Gateway-t futtató Android-eszközön mindig kapcsold be a **Ne zavarjanak** módot! Ellenkező esetben a készülék értesítési hangjai – például üzenet- és rendszerértesítések – a rádió adásába kerülhetnek.
>
> **RÁDIÓFREKVENCIA-HASZNÁLAT – MINDENKI SAJÁT FELELŐSSÉGÉRE!** A felhasználó felelőssége, hogy az adott országban jogszerűen használható rádiófrekvenciákat és frekvenciasávokat válassza. Üzembe helyezés és adás előtt mindenki tájékozódjon a helyi frekvenciaszabályozásról, az engedélyezési és készülékhasználati feltételekről, valamint az esetleges teljesítménykorlátozásokról. Kétség esetén kérjen tájékoztatást az illetékes hírközlési hatóságtól.

![Android](https://img.shields.io/badge/ANDROID-3D3D3D?style=for-the-badge&logo=android&logoColor=white) ![Zello](https://img.shields.io/badge/ZELLO-F36C21?style=for-the-badge&logoColor=white) ![Radio Gateway](https://img.shields.io/badge/RADIO_GATEWAY-171717?style=for-the-badge&logoColor=white) ![Version](https://img.shields.io/github/v/release/szotsy/Zello-Android-Radio-Gateway?display_name=tag&style=for-the-badge&label=VERSION&color=F36C21)

**[📚 Magyar és angol tudásbázis / HU & EN documentation](wiki/README.md)**


## ⬇️ Orfeusz Gateway – APK letöltése

**LEGFRISSEBB STABIL KIADÁS**

**[⬇️ APK LETÖLTÉSE – közvetlen, egykattintásos letöltés](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest/download/Orfeusz.Gateway.apk)**

A fenti hivatkozás mindig a legfrissebb stabil kiadás telepítőjét tölti le. Nem kell a GitHub Assets listájában keresgélned.

[Összes kiadás és korábbi verziók megtekintése](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases)

> **Licenc:** az **1.10.75-ös verziótól** a forráskód **GNU GPL-3.0-only** licenc alatt érhető el. A kód a licenc feltételei szerint használható, módosítható és továbbterjeszthető; bináris változat terjesztésekor a GPL forráskódra és licencmegjelölésekre vonatkozó követelményeit is teljesíteni kell. Az 1.10.72–1.10.74 verziókra és a korábbi kiadásokra az eredeti közzétételükkor mellékelt licencfeltételek vonatkoznak. A hivatalos licencszöveg az angol [LICENSE](LICENSE) fájlban található; magyar összefoglaló a [LICENC_HU.md](LICENC_HU.md), a váltás hatóköre a [LICENSING.md](LICENSING.md), a külső összetevők jegyzéke a [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md), a márkaszabályzat pedig a [TRADEMARK.md](TRADEMARK.md) fájlban olvasható. A GPL nem ad engedélyt az Orfeusz Gateway név és embléma védjegyszerű használatára.


<details>

<summary><strong>Letöltés és telepítés</strong></summary>


**A legtöbb felhasználónak nem kell a forráskódot klónoznia vagy Android Studio-t használnia.** A kész, telepíthető alkalmazást a hivatalos GitHub Releases oldalról töltsd le.

### 1. Az APK letöltése

1. Nyisd meg az [Orfeusz Gateway legfrissebb kiadását a GitHub Releases oldalon](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest).
2. A legfrissebb kiadás **Assets** részén keresd meg az `.apk` kiterjesztésű telepítőfájlt. A fájl neve például: `Orfeusz.Gateway_v1.10.63.apk`.
3. Koppints az APK fájlra, és töltsd le a telefonodra.
4. Csak a fenti hivatalos projektoldalról származó APK-t telepítsd. A **Source code (zip)** és **Source code (tar.gz)** fájlok a fejlesztői forráskódot tartalmazzák, nem a normál felhasználóknak szánt telepítőt.

### 2. Telepítés Androidon

1. Nyisd meg a letöltött APK-t az értesítési sávból vagy a telefon **Letöltések** mappájából.
2. Ha az Android kéri, engedélyezd az adott alkalmazásnak – például a böngészőnek vagy a fájlkezelőnek –, hogy ebből a forrásból alkalmazásokat telepíthessen. A beállítás neve Android-verziótól és gyártótól függően eltérhet (például **Ismeretlen alkalmazások telepítése**).
3. Lépj vissza a telepítőhöz, majd válaszd a **Telepítés** lehetőséget.
4. A telepítés befejezése után nyisd meg az **Orfeusz Gateway** alkalmazást.

**Fontos – egyszeri átállás a hivatalos 1.10.67-es kiadásra:** A projekt a debug aláírású tesztverziókról átállt a hivatalos kiadói aláírókulcs használatára. Emiatt az Android nem tudja frissítésként telepíteni a hivatalos 1.10.67-es APK-t a korábbi debug kulccsal aláírt alkalmazásra. Az 1.10.67-es verzió hivatalos projektoldalról történő telepítése előtt **távolítsd el a jelenleg telepített Orfeusz Gateway alkalmazást**, majd telepítsd a letöltött 1.10.67-es APK-t. Az eltávolítás törli az alkalmazás helyi adatait és beállításait, ezért előtte jegyezd fel azokat a beállításokat, amelyeket később vissza szeretnél állítani. Ez egyszeri átállás: a későbbi, ugyanazzal a hivatalos kiadói kulccsal aláírt verziók már normál frissítésként telepíthetők.

### 3. Első indítás és rádió csatlakoztatása

1. Első indításkor olvasd el, és add meg az alkalmazás által ténylegesen kért Android-engedélyeket.
2. Válaszd ki az adaptert és az üzemmódot. A hagyományos USB-UART mellett az **1.11.7-es verziótól CH914x BLE–UART Bluetooth adapterrel is működik a rendszer**: az alkalmazás BLE-eszközöket keres, csatlakozik, és kezeli az RTS-adásvezérlést, valamint a CTS-visszajelzést. Így olyan Android-eszközökön is használható, ahol az USB/OTG adatkapcsolat és a töltés egyidejű megoldása nehézkes. USB-UART adapter nélkül a Zello VOX mód is használható, megfelelő audio-kábellel.
3. Az 1.11.3-as VOX funkció egyelőre **pre-release, tesztverziós lehetőség**. [Az 1.11.3-as tesztverzió letöltése és részletei](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/tag/1.11.3). A hagyományos UART/CTS–RTS módhoz továbbra is kompatibilis USB–UART adapter szükséges; a rádiótípus nincs UV-5R-re vagy BF-888S-re korlátozva, megfelelő bekötési pontok és elektromos illesztés mellett más rádió is használható. A részletes bekötést a [magyar bekötési útmutató](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) ismerteti.
4. A Zello alkalmazásnak is telepítve és használatra beállítva kell lennie az Android-eszközön.
5. Ellenőrizd az Orfeusz Gateway felületén a csatlakozási állapotokat, mielőtt rádiós forgalmazást kezdesz.
6. Kapcsold be az Android-eszközön a **Ne zavarjanak** módot, és ellenőrizd, hogy aktív marad. Ez kötelező üzemi beállítás: másként a telefon értesítési hangjai is kimehetnek a rádió adásába.

**Fontos:** a telepítés önmagában nem elegendő a rádiós gateway működéséhez. Szükséges a kompatibilis, megfelelően bekötött rádiós hardver, a Zello alkalmazás, valamint stabil tápellátás és internetkapcsolat.

### Biztonsági figyelmeztetés

Mivel az alkalmazás nem a Google Play Áruházból, hanem közvetlenül a GitHubról települ, az Android vagy a Play Protect figyelmeztetést jeleníthet meg. Ez önmagában nem bizonyítja, hogy az alkalmazás kártékony, de **ne hagyj figyelmen kívül konkrét kártevő-észlelést**. Mindig ellenőrizd a letöltés forrását, és csak a hivatalos [GitHub Releases](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest) oldalról származó fájlt használd.

</details>

<details>

<summary><strong>OG Remote – böngészős távoli felügyelet</strong></summary>

Az **OG Remote** segítségével egy másik eszköz böngészőjéből, helyi hálózaton keresztül felügyelheted és kezelheted az Orfeusz Gateway kapuállomást. A felügyelethez használt eszközre nem kell külön alkalmazást telepíteni.

Az 1.11.7-es verzióban a távoli felület már a **BLE-adapter kezelését és a BLE-eszköz jelszintjét** is megjeleníti. Követhető továbbá a Gateway által használt aktív hálózat (Wi-Fi vagy mobilhálózat) jelerőssége. A felület frissített állapotjelzésekkel és távoli vezérléssel segíti a kapuállomás felügyeletét.

A Gateway futhat telefonon, táblagépen vagy állandóan telepített Android-eszközön. Az állapotát PC-ről, laptopról vagy másik telefonról is ellenőrizheted anélkül, hogy fizikailag hozzá kellene férned a Gateway-t futtató készülékhez.

[**OG Remote – részletes bemutató és útmutató**](https://szotsy.github.io/Zello-Android-Radio-Gateway/remote.html)

![OG Remote – Gateway áttekintés](images/OGR1.jpg)

![OG Remote – eszköz- és kapcsolatállapot](images/OGR2.jpg)

![OG Remote – távoli vezérlés](images/OGR3.jpg)

![OG Remote – diagnosztika](images/OGR4.jpg)

</details>

<details>

<summary><strong>Mire szolgál az Orfeusz Gateway?</strong></summary>


Az **Orfeusz Gateway** egy Android-alapú rádiós átjáróalkalmazás, amely lehetővé teszi a hagyományos rádióforgalom és a Zello-hálózat kétirányú összekapcsolását.

A rendszer segítségével a hagyományos rádióval leadott adás eljuthat a Zello felhasználóihoz, a Zello felől érkező hang pedig továbbítható a csatlakoztatott rádióra. Így a két különböző kommunikációs rendszer használói közvetlenül kommunikálhatnak egymással.

Ennek köszönhetően azok is bekapcsolódhatnak a rádiós kommunikációba, akiknek nincs saját kézi rádiójuk: elegendő egy internetkapcsolattal rendelkező okostelefon és a Zello alkalmazás.

A lehetőségek azonban itt nem érnek véget! Ha egy másik földrajzi helyen is működik egy Zello-kapuállomás, a két kapuállomás segítségével a hagyományos rádióforgalom akár a világ másik felére is eljuthat.

**Minél több kapuállomás csatlakozik ugyanahhoz a Zello-csoporthoz, annál több földrajzi helyre juthat el az adásod.** Gondolj bele: akár otthon, a kanapén ülve, a kezedben tartott kis kézi rádióval is megszólíthatsz másik városban, országban vagy akár egy másik kontinensen lévő rádiósokat – feltéve, hogy ott is működik egy megfelelően beállított kapuállomás.

Az Orfeusz Gateway tehát **összekapcsolja a hagyományos rádiózás egyszerűségét az internet által biztosított földrajzi szabadsággal**, valódi, kétirányú kommunikációs lehetőséget teremtve a rádió és a Zello között.

> **Fontos – rádióválasztás és illesztés:** az Orfeusz Gateway használata nem korlátozódik a Baofeng UV-5R vagy BF-888S típusokra. **Megfelelő bekötési pontok ismeretében elvileg bármely olyan rádió használható, amelynek hang- és vezérlőjelei megfelelően illeszthetők a rádióinterfészhez.** Azonosítani kell a mikrofonbemenetet (MIC), a hangszórókimenetet, a PTT-t, valamint ahol szükséges, a squelch jelet; ellenőrizni kell a jelszinteket, a közös földelést és az elektromos illesztést is. A rádiót nem szabad ellenőrzés nélkül közvetlenül az interfészre kötni. Az UV-5R bekötése egy konkrét példa, nem kizárólagos követelmény. A támogatott és vizsgálat alatt álló USB–UART adapterek aktuális állapotát a [nyilvános kompatibilitási lista](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility.html) tartalmazza; a konkrét adapterpanelen a CTS, GND és RTS jeleknek ténylegesen elérhetőknek kell lenniük. A rádióinterfész bekötési rajza és alkatrészlistája a [bekötési útmutatóban](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) található.

</details>

<details>

<summary><strong>A régi PC-s Zello-kapuállomások kiváltása</strong></summary>


Az Orfeusz Gateway a korábbi, PC-n futó Zello-kliensre épülő rádiós kapuállomások Android-alapú alternatívája. A régi PC-s Zello-kliens kivezetése után sem kell feltétlenül lemondanod a már meglévő rádiós kapuállomásodról: az Orfeusz Gateway segítségével ismét használatba veheted, és a kapuállomás működését egy Android-eszközre helyezheted át.

Így a korábban kiépített rádiós rendszered – megfelelő, kompatibilis rádióval és interfésszel – tovább használható, PC-s Zello-kliens nélkül. **Fontos:** a meglévő hardver közvetlen újrahasználhatósága a kialakításától függ. A rádió típusa önmagában nem korlátozás: a lényeg a megfelelő hang- és vezérlőpontok azonosítása, az elektromos illesztés, valamint a kompatibilis USB–UART adapter használata.

</details>

<details>

<summary><strong>Kompakt, önálló mobil kapuállomás – számítógép nélkül</strong></summary>


Az Orfeusz Gateway egyik legnagyobb előnye, hogy a kapuállomás vezérléséhez nincs szükség külön laptopra vagy asztali számítógépre. **Maga az Androidos telefon futtatja az alkalmazást és látja el a gateway számítási, hálózati és vezérlési feladatait.** A telefonhoz a rádióinterfészt és a megfelelő rádiót kell csatlakoztatni; a működéshez természetesen tápellátásra és internetkapcsolatra is szükség van.

Ezzel egy egyszerűbb, kompakt mobil kapuállomás építhető, amelynél a központi számítógép, a kijelző, az akkumulátor és a mobil adatkapcsolat egyetlen készülékben rendelkezésre áll. Egy Raspberry Pi-alapú megoldáshoz képest így kevesebb különálló számítógépes alkatrészt és kiegészítőt kell összeállítani. Ez nem jelenti azt, hogy minden Raspberry Pi-nél fizikailag kisebb: például a Raspberry Pi Zero 2 W önmagában is rendkívül apró. Az előny a telefonba integrált funkciókban és az egyszerűbb rendszer-összeállításban rejlik.

A mobil kialakítás többféle felhasználást tesz lehetővé:

- **Járműbe telepítve:** kitelepülés vagy rendezvény idején a kapuállomás az autóban maradhat, így a jármű mobil kommunikációs csomópontként működhet.
- **Hordozható egységként:** a telefon, a rádió és az interfész egy kompakt, megfelelően rögzített és védett dobozba építhető.
- **Ideiglenes terepi telepítésként:** túrák, nagy kiterjedésű területek bejárása vagy rendezvények során a kapuállomás egy alkalmas helyen kihelyezhető, ha ott biztosítható a stabil tápellátás, az internetkapcsolat és a rádiós lefedettség.

A terepi használatnál a készülékeket védeni kell az esőtől, portól, túlmelegedéstől és mechanikai sérülésektől. A mobiltelefonos kialakítás egyszerűsíti a kapuállomás telepítését, de nem helyettesíti a megfelelő rádiós antennát, a stabil tápellátást és a használati helyen elérhető internetkapcsolatot.

### Folyamatos, 0–24 órás üzem – tápellátás és akkumulátorvédelem

Ha a Gateway-t futtató Android-eszköz folyamatos tápellátást kap, vagy napi 24 órában üzemel, és a készülék rendelkezik akkumulátorvédelmi vagy töltési korlátozási funkcióval, **érdemes a töltési maximumot 80%-ra állítani**. Ez csökkentheti az akkumulátor tartósan magas töltöttségen tartásából eredő igénybevételt. A funkció neve és elérhetősége gyártónként, modellenként és Android-verziónként eltérhet; a készülék beállításaiban keresd például az Akkumulátorvédelem, Töltésvédelem vagy Töltési korlát lehetőséget.

A rádióinterfész USB–UART adapterének csatlakoztatása mellett az Android-eszköz folyamatos töltéséhez olyan **USB-C OTG hub szükséges, amely támogatja a PD pass-through töltést (USB-C PD töltésátengedés)**. A hub USB-adatkapcsolatot biztosít az USB–UART adapter számára, miközben a PD bemenetén keresztül a telefon vagy táblagép is tölthető marad. Kereséshez használd például ezeket a kifejezéseket: *USB-C OTG hub PD pass-through*, *USB-C OTG hub with charging* vagy *USB-C hub PD töltésátengedéssel*.

Régebbi, micro-USB csatlakozós készülékeknél az ennek megfelelő megoldás az **OTG Y-kábel töltőbemenettel**. Vásárlás előtt ellenőrizd, hogy az adott hub vagy kábel valóban támogatja-e az egyidejű USB-host/adatkapcsolatot és a készülék töltését, továbbá hogy az Android-eszközöd is képes-e erre. Nem minden OTG adapter és nem minden telefon támogatja ezt a működést. Használj a készülékhez megfelelő teljesítményű, megbízható tápegységet.

</details>

<details>

<summary><strong>Szükséges hardver és dokumentáció</strong></summary>


- Megfelelő rádió – nem kizárólag Baofeng UV-5R vagy BF-888S használható.
- A kiválasztott rádióhoz illesztett audio/PTT rádióinterfész vagy megfelelő közvetlen kábelezés.
- **USB–UART mód:** kompatibilis USB-adapter, amelyen a CTS, GND és RTS jelek elérhetők.
- **Bluetooth BLE–UART mód:** WCH CH914x BLE-UART adapter, amely Bluetooth-kapcsolaton keresztül biztosítja az UART adatkapcsolatot, RTS-adásvezérléssel és CTS-visszajelzéssel.
- **Zello VOX mód:** az 1.11.3-as pre-release tesztverzióban USB–UART adapter nélkül is használható; ehhez egy megfelelő audio-kábel szükséges a telefon és a rádió közé. Ez még tesztelés alatt álló funkció.
- Az USB–UART adapterek igazolt és vizsgálat alatt álló típusait a [nyilvános kompatibilitási lista](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility.html) tartalmazza.

**Bekötési dokumentáció:** a rádióinterfész kapcsolási rajza és részletes alkatrészlistája a [magyar bekötési útmutatóban](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html), az angol változat pedig [itt](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html) érhető el.

### Bekötési példa: Baofeng UV-5R – alaplapi pontok

Az alábbi bekötés egy konkrét példa, amely a **Baofeng UV-5R 5R-ver22 / 160402 alaplapváltozathoz** tartozik. Más rádiók esetén a saját készülék megfelelő mikrofon-, hangszóró-, PTT- és szükség esetén squelch pontjait kell azonosítani és az interfészhez illeszteni.

| Szám | Vezeték színe | Funkció |
|---:|---|---|
| 1 | Zöld | Rádió squelch |
| 2 | Fekete | GND |
| 3 | Piros | PTT |
| 4 | Fehér | Rádió hangszóró |
| 5 | Sárga | Rádió mikrofon (MIC) |

![Baofeng UV-5R 5R-ver22 160402 alaplap bekötése – 1. kép](images/BF-UV5Rwiring.jpg)

![Baofeng UV-5R 5R-ver22 160402 alaplap bekötése – 2. kép](images/BF-UV5Rwiring2.jpg)

**Fontos:** a bekötési pontok alaplapverziónként eltérhetnek. Forrasztás előtt minden esetben azonosítsd és ellenőrizd a pontokat a saját rádiódban! A rádió saját mikrofonját és hangszóróját el kell távolítani.

### Opcionális hűtés – folyamatos, 0–24 órás üzemhez

A rádióinterfészhez opcionális hűtés is kialakítható. Ezt akkor érdemes megfontolni, ha a gateway tartósan, folyamatosan, akár napi 24 órában fog működni. Az alapkapcsolásnak nem kötelező része.

**Külső tápegység:** 0–24 órás üzemre kialakított rendszer esetén az UV-5R rádióhoz külön külső, **8,4 V / 2 A**-es tápegység szükséges.

![Orfeusz Gateway opcionális hűtés – 1. kép](images/Opcionális1.jpg)

![Orfeusz Gateway opcionális hűtés – 2. kép](images/Opcionális2.jpg)

Részletek és a képek a [magyar bekötési útmutatóban](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) is megtalálhatók.

**Nem kell megijedni az építéstől!** Ha forrasztottál már korábban, a kapcsolási rajzok alapján minimális forrasztási és elektronikai ismerettel is meg tudod építeni. Nem szükséges hozzá komoly elektronikai szaktudás – egy kis türelem és alapvető kézügyesség elegendő.

- Csomagnév: `com.videotourzala.zellogateway`
- GitHub-repó: `szotsy/Zello-Android-Radio-Gateway`
- Alapértelmezett ág: `main`


</details>

<details>

<summary><strong>Hardvergaléria</strong></summary>


A következő képek az eredeti Orfeusz Gateway rendszerről készült fényképek alapján, AI segítségével újrarenderelt bemutatóképek. A képek az eredeti rendszer megjelenését és felépítését szemléltetik, azonban az újrarenderelés miatt **az elektromos kapcsolás, a bekötések és az apró elektronikai részletek nem feltétlenül pontosak**. A rádióinterfész bekötési rajza és az alkatrészlista a [magyar bekötési útmutatóban](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) érhető el. Építés előtt mindig ellenőrizd a saját alkatrészeid és rádiód tényleges bekötését.

| A teljes rendszer | A rádióinterfész | Belső elektronikai részlet |
|---|---|---|
| ![A teljes Orfeusz Gateway rendszer látványterve](images/Gateway-system-illustration.png) | ![A rádióinterfész látványterve](images/Radio-interface-illustration.png) | ![A rádióinterfész belső részletének látványterve](images/Radio-interface-detail-illustration.png) |

</details>

<details>

<summary><strong>Képernyőképek</strong></summary>


Az alábbi aktuális alkalmazásképernyők a kapuállomás főbb állapotait és beállításait mutatják be.

| Vételi kapu | Nincs kapcsolat |
|---|---|
| ![Vételi kapu](images/Vetelezakapu.jpg) | ![Nincs kapcsolat](images/Nincskapcsolat.jpg) |

| Egyéb menü | Csatlakozva |
|---|---|
| ![Egyéb menü](images/Egyebekmenü.jpg) | ![Csatlakozva](images/Csatlakozva.jpg) |

| Beállítások | Adásban |
|---|---|
| ![Beállítások](images/Beállítások.jpg) | ![Adásban](images/Adásbanakapu.jpg) |

</details>

<details>

<summary><strong>Android-biztonsági figyelmeztetések és engedélyek</strong></summary>


### Ha az Android figyelmeztet az alkalmazásra

Az Orfeusz Gateway-t a GitHub Releases oldalról, a Google Play Áruházon kívül lehet letölteni és telepíteni. Emiatt az Android vagy a Google Play Protect a telepítéskor biztonsági figyelmeztetést jeleníthet meg, illetve külön ellenőrzést kérhet. **Egy ilyen figyelmeztetés önmagában nem bizonyítja, hogy az alkalmazás kártékony.**

Az alkalmazást kifejezetten a Zello és a csatlakoztatott rádió közötti kétirányú hangkapcsolat, valamint az USB–UART kapcsolat és a rádióinterfész vezérlésére fejlesztem. Nem célja a készülék károsítása vagy a felhasználó megtévesztése. A telepítés előtt mindig ellenőrizd, hogy az APK-t a projekt hivatalos [GitHub Releases oldaláról](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest) töltötted-e le. Ismeretlen forrásból származó, átnevezett vagy módosított APK telepítését nem javaslom. Ha a rendszer konkrét kártevőt azonosít, ne hagyd figyelmen kívül a jelzést; ellenőrizd a fájl eredetét és a kiadás hitelességét.

### Ne zavarjanak mód – kötelező üzemi beállítás

Az Orfeusz Gateway-t futtató Android-eszközön a rádiós üzem teljes ideje alatt legyen bekapcsolva a **Ne zavarjanak** mód. Ha ez nincs aktiválva, a telefon értesítési hangjai – például üzenetjelzések, alkalmazásértesítések vagy rendszerhangok – a rádió hangkimenetén keresztül adásba kerülhetnek. Ez zavarhatja a rádióforgalmazást, és nem kívánt hangot juttathat a rádióhálózatba.

A Ne zavarjanak módot még a gateway használatának megkezdése előtt kapcsold be, és ellenőrizd, hogy az üzemeltetés alatt nem kapcsol ki automatikusan. A pontos menüútvonal Android-verziónként és gyártónként eltérhet.

### Szükséges Android-engedélyek

A hibátlan működéshez az alkalmazás által ténylegesen kért Android-engedélyeket meg kell adni. Az engedélyek megtagadása vagy későbbi visszavonása egyes funkciókat – például a hangkezelést vagy a háttérben történő működést – korlátozhatja, ezért a Zello és a rádió közötti kapcsolat nem feltétlenül fog megfelelően működni.

- Első indításkor olvasd el az Android engedélykéréseit, és add meg az alkalmazás működéséhez kért engedélyeket.
- USB–UART adapter csatlakoztatásakor engedélyezd az Android által megjelenített USB-eszköz-hozzáférést is.
- Ha korábban megtagadtál egy engedélyt, az Android **Beállítások → Alkalmazások → Orfeusz Gateway → Engedélyek** menüpontjában ellenőrizheted és módosíthatod. A menüpontok neve Android-verziónként és gyártónként eltérhet.
- Az engedélyeket csak a hivatalos alkalmazásnak add meg, és csak az Android által ténylegesen felkínált kéréseket hagyd jóvá.

</details>

<details>

<summary><strong>Kiadási állapot</strong></summary>


- A legfrissebb stabil kiadás verziója automatikusan követhető a [GitHub Releases oldalon](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest).
- Version Code: **100**.
- A legfrissebb APK a [GitHub Releases oldalról](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest) tölthető le.
- Új GitHub Release csak a ténylegesen lefordított és ellenőrzött APK-val készüljön.

</details>

<details>

<summary><strong>1.10.57 – Kiadási megjegyzések</strong></summary>


- A háttérszolgáltatás értesítésének címe: **Orfeusz Gateway aktív**.
- Az értesítésre koppintva megnyílik az Orfeusz Gateway alkalmazás.
- A Zello-kapcsolati állapotjelző panel kattintható: elindítja a Zello alkalmazást, vagy előtérbe hozza, ha már fut.
- Figyelmeztetés jelenik meg, ha a Zello nem indítható el.
- Az értesítések magyar, angol, német és orosz nyelven érhetők el.
- A meglévő USB–UART-, RTS-, CTS- és PTT-vezérlési logika változatlan maradt.

</details>

<details>

<summary><strong>Frissítési rendszer</strong></summary>


### Régi telepítések migrációja

A gyökérben lévő `update.json` a régi, JSON-alapú frissítőt használó telepítések kompatibilitása miatt marad meg. Változatlanul megmarad a régi telepítések kompatibilitása miatt; az új frissítési rendszer a GitHub Releases API-t használja.

### Új frissítési rendszer

Az 1.10.46-tól az alkalmazás a GitHub Releases API-n keresztül keresi a legújabb stabil kiadást:

`https://api.github.com/repos/szotsy/Zello-Android-Radio-Gateway/releases/latest`

Az alkalmazás a GitHub Release tagjét a telepített Gradle-verzióval hasonlítja össze. APK-assetet csak akkor keres, ha valóban újabb kiadás érhető el.

</details>

<details>

<summary><strong>Kiadás publikálása</strong></summary>


A kiadások előkészítésének, ellenőrzésének és publikálásának lépéseit a [RELEASE_PROCESS.md](RELEASE_PROCESS.md) dokumentum tartalmazza. A kiadási folyamat ellenőrzi a verziózott APK-t, létrehozza az állandó nevű letöltési példányt, és SHA-256 ellenőrzőösszeget tesz közzé.

</details>

<details>

<summary><strong>APK-elnevezés</strong></summary>


A release tag és az APK neve egyezzen a kiadás verziójával. Például az 1.10.50 kiadás APK assetje:

`Orfeusz.Gateway_v1.10.50.apk`

</details>

<details>

<summary><strong>Tesztelt készülékek</strong></summary>


Az alkalmazást az alábbi Android-eszközökön teszteltem:

<!-- TESTED_DEVICES_TABLE_START -->
| Készülék | Tesztállapot |
|---|---|
| Samsung Galaxy S23 | Tesztelve |
| Samsung Galaxy Tab A7 | Tesztelve |
| Xiaomi Redmi Note 8 | Tesztelve |
| Xiaomi Redmi A5 | Tesztelve |
<!-- TESTED_DEVICES_TABLE_END -->

A felsorolás a ténylegesen tesztelt készülékeket tartalmazza. Más készülékeken és Android-verziókon a működés nincs automatikusan igazolva.

</details>

<details>

<summary><strong>Android-verzió kompatibilitás</strong></summary>


- **Minimálisan támogatott Android-verzió: Android 6.0 (Marshmallow, API 23).**
- A forrásprojekt minSdk beállítása alapján az alkalmazás Android 6.0-tól újabb Android-verziókon is telepíthető.
- Az Android 11-től bevezetett csomagláthatósági szabályokat a Manifestben deklarált Zello-csomaglekérdezések kezelik; ez a régebbi Android-verziók működését nem korlátozza.
- A minimális Android-verzió a projekt beállítása, nem jelenti azt, hogy minden Android-verzióval és készülékkel külön tesztelve lett. A ténylegesen tesztelt készülékeket a „Tesztelt készülékek” rész sorolja fel.

</details>

<details>

<details>

<summary><strong>1.11.7 – Kiadási megjegyzések</strong></summary>

- WCH CH914x Bluetooth BLE–UART adapter támogatása: eszközkeresés, csatlakozás, RTS-adásvezérlés és CTS-visszajelzés.
- Egységes BLE/USB adapterkezelés, az USB-UART működés megőrzésével és az adapterek közötti váltás támogatásával.
- BLE-kapcsolat- és jelszintfigyelés, megbízhatóbb GATT-kommunikáció és PTT-állapot-helyreállítás.
- OG Remote: BLE-vezérlés, BLE-eszköz jelszintje, valamint a Gateway aktív Wi-Fi-/mobilhálózati jelerősségének kijelzése.
- Fejlesztett VOX-útmutató, headsetfelismerés és pontosabb PTT/CTS/RTS időzítési diagnosztika.
- Papagáj mód: AGC, look-ahead limiter, zajcsökkentés és beszéd/digitális rádió hangprofilok.
- Javított Bluetooth- és helymeghatározási engedélykezelés, első indítási tájékoztatók és stabilitás.

**Minimum Android:** 6.0 (API 23)

[Az 1.11.7-es kiadás és APK](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/tag/1.11.7).

</details>

<summary><strong>1.10.63 – Kiadási megjegyzések</strong></summary>


- Új, lépésről lépésre vezető első indítási engedélysegéd.
- Magyarázatot ad és kéri a mikrofonengedélyt, kezeli az értesítési engedélyt, valamint segít az akkumulátor-optimalizálás alóli kivétel beállításában.
- A hiányzó engedélyek később is ellenőrizhetők és megadhatók; az USB/USB–UART-hozzáférés továbbra is külön Android USB-engedélykéréssel működik.
- Az engedélysegéd magyar, angol, német és orosz nyelven érhető el.
- A meglévő USB–UART-, RTS-, CTS- és PTT-vezérlési logika változatlan.

**Version Code:** 100 · **Minimum Android:** 6.0 (API 23)

A kiadás APK-ja: [Orfeusz.Gateway_v1.10.63.apk](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/download/1.10.63/Orfeusz.Gateway_v1.10.63.apk).

</details>

<details>

<summary><strong>1.10.62 – Kiadási megjegyzések</strong></summary>


- Nagy képernyőkön (legalább 700 dp rendelkezésre álló szélességnél) kétoszlopos elrendezés: bal oldalon az USB–UART-, rádió- és Zello-állapotjelzések, jobb oldalon a kezelőgombok.
- Keskeny, telefonos képernyőkön megmarad az eredeti egyoszlopos elrendezés.
- A lefelé görgetést jelző nyíl csak akkor látható, ha további görgethető tartalom van.
- A Zello telepítettségi állapotának frissítése eseményvezérelt; nincs folyamatos lekérdezés.
- A Zello Play Áruház-hivatkozása a `com.loudtalks` csomagazonosítót használja.
- Az USB–UART-, RTS-, CTS- és PTT-vezérlési logika változatlan.

**Version Code:** 99 · **Minimum Android:** 6.0 (API 23)

A kiadás APK-ja: [Orfeusz.Gateway_v1.10.62.apk](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/download/1.10.62/Orfeusz.Gateway_v1.10.62.apk).

</details>

<details>

<summary><strong>Hardverkompatibilitás</strong></summary>


**Bluetooth BLE–UART adapter:** az 1.11.7-es verzió támogatja a WCH CH914x családot, eszközkereséssel, BLE-csatlakozással, RTS-adásvezérléssel és CTS-visszajelzéssel. A támogatás a CH914x BLE-UART adapterekre vonatkozik; a pontos adapterváltozat és a bekötés ellenőrzése továbbra is szükséges.

**USB–UART adapterek:** a kompatibilitási lista mutatja az igazolt, tesztelés alatt álló és még nem igazolt típusokat.

Vásárlás előtt ellenőrizd a [nyilvános USB–UART kompatibilitási listát](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility.html). Az adapterpanelnek a CTS, GND és RTS jeleket ténylegesen ki kell vezetnie.

</details>

<details>

<summary><strong>USB–UART adapter-kompatibilitás és vizsgálati kérelem</strong></summary>


Az adapterek neveit, azonosítóit, tesztállapotát és megjegyzéseit a [központi USB–UART kompatibilitási nyilvántartás](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility.html) szolgáltatja. Ez az egyetlen hiteles adatforrás; vásárlás előtt mindig ezt ellenőrizd.

Új adapter vizsgálatát a [kompatibilitási kérelem űrlapján](https://github.com/szotsy/Zello-Android-Radio-Gateway/issues/new?template=usb_uart_compatibility.yml) kérheted. A kérelmek GitHub Issue-ként követhetők.

</details>

<details>

<summary><strong>Üzembiztonság</strong></summary>


- Az USB–UART RTS/CTS és PTT vezérlés a kapuállomás kritikus működési része.
- Más funkciók vagy felületi elemek módosításakor a rádióvezérlési logikát nem szabad indokolatlanul megváltoztatni.
- A „Zello telepítve” jelzés nem bizonyítja az élő Zello-kapcsolatot.
- A frissítés kézzel indítható; automatikus háttér-ellenőrzés és automatikus telepítés nincs.

</details>

<details>

<summary><strong>Fejlesztési szabályok</strong></summary>


- A Gradle `versionName` és `versionCode`, az alkalmazásban megjelenő verzió, a diagnosztikai napló és a kiadási leírás legyen összhangban.
- Az alkalmazás egyetlen verzióforrása az `AppVersion.java` (`VERSION_NAME` és `VERSION_CODE`). A Gradle ebből állítja be az APK verzióadatait; a fejléc és a diagnosztikai napló ugyanezt az osztályt használja.
- A buildelést és a készüléken történő ellenőrzést a kiadás publikálása előtt külön el kell végezni.
- A teljes AndroidIDE-forrásprojekt külön, verziószámmal elnevezett ZIP-csomagban készül.



</details>

<details>

<summary><strong>Licenc és közreműködés</strong></summary>


A GitHub-repó nyilvános, de ez **nem jelent szabad módosítási vagy továbbfejlesztési engedélyt**. A projekt egyedi felhasználási licencet alkalmaz, nem OSI-minősítésű nyílt forráskódú licencet. A forráskód megtekinthető és letölthető; módosítása, átdolgozása és módosított változat terjesztése kizárólag a jogosult előzetes írásbeli engedélyével lehetséges. A módosítatlan APK használatára és változatlan továbbadására a LICENSE fájlban rögzített feltételek vonatkoznak.

</details>

<details>

<summary><strong>Védjegynyilatkozat és függetlenség</strong></summary>


Az **Orfeusz Gateway független, külső fejlesztésű projekt**, amelyet ingyenesen terjesztek. Az alkalmazásért nem kérek vételárat vagy licencdíjat. A projekt nem áll kapcsolatban a Zello, Inc. vállalattal, nem annak hivatalos terméke, és nem rendelkezik a Zello hivatalos támogatásával, szponzorációjával vagy jóváhagyásával.

A **Zello** név és a kapcsolódó védjegyek jogosultja a Zello, Inc. A megnevezést kizárólag a kompatibilitás és a kapcsolódó funkcionalitás tényszerű leírására használom. Az Orfeusz Gateway név, arculat és projekt önálló; a megjelenítés nem sugall hivatalos partnerséget vagy jóváhagyást.

</details>