# KT1: dizajn sistema, dijagram sekvenci i model podataka

## 1. Dizajn sistema

### 1.1 Arhitektura

```mermaid
flowchart LR
    kupac([Kupac u pregledaču])
    mobilna([Mobilna aplikacija banke])

    subgraph Parking
        pbe["Parking servis<br/>Spring Boot i Thymeleaf, :8081"]
        pdb[("parking baza, :5433")]
    end

    subgraph PSP
        sbe["PSP servis<br/>Spring Boot i Thymeleaf, :8082"]
        sdb[("psp baza, :5434")]
    end

    subgraph Banka
        bbe["Banka<br/>Spring Boot i Thymeleaf, :8083"]
        bdb[("bank baza, :5435")]
    end

    kurs["API kursne liste"]

    kupac -->|stranice parkinga, prijava| pbe
    kupac -->|izbor načina plaćanja| sbe
    kupac -->|forma za karticu| bbe
    pbe -->|inicijalizacija i provera statusa, API ključ| sbe
    sbe -->|callback sa ishodom| pbe
    sbe -->|zahtev za link i provera statusa, HMAC potpis| bbe
    mobilna -.->|QR plaćanje, odbrana| bbe
    sbe -.->|kurs za QR, odbrana| kurs
    pbe --- pdb
    sbe --- sdb
    bbe --- bdb
```

Isprekidane veze pripadaju konačnoj odbrani.

### 1.2 Odgovornosti komponenti

| Komponenta | Odgovornost |
| --- | --- |
| Parking servis | korisnici, vozila, zone i cenovnik, obračun cene, sesije i nalozi za plaćanje, aktiviranje sesije samo posle potvrđenog plaćanja |
| PSP | posrednik između klijenata (parking) i banke: prima zahtev za transakciju, nudi korisniku načine plaćanja, poziva banku, prati ishod i javlja ga klijentu |
| Banka | čuva račune i kartice, prikazuje formu za unos kartice, validira podatke, rezerviše sredstva, odlučuje o ishodu |

Parking ne zna ništa o kartici ni o banci, razgovara samo sa PSP-om. Podaci kartice se unose samo na bankinoj stranici i nikad ne prolaze kroz parking ni PSP.

### 1.3 Tehnologije

| Sloj | Izbor |
| --- | --- |
| Jezik i okvir | Java 21, Spring Boot 4.2 |
| Baza | PostgreSQL 16, po jedna baza za svaki servis, u Docker kontejnerima |
| Šema baze | Flyway migracije, `ddl-auto=validate` (Hibernate samo proverava da entiteti odgovaraju šemi) |
| Korisnički interfejs | Thymeleaf stranice unutar svakog servisa, bez posebnog frontend projekta |
| Bezbednost | Spring Security, BCrypt, HMAC-SHA256, SHA-256 |
| Komunikacija između servisa | REST (JSON), `RestClient` |

Stranica za unos kartice mora da pripada banci, a stranica za izbor načina plaćanja PSP-u, kao kod pravih sistema, da trgovac (parking) nikad ne vidi podatke kartice. Zato je server-side prikaz (Thymeleaf) prirodan izbor: nema CORS-a, a CSRF zaštita je ugrađena.

### 1.4 Autentifikacija i zaštita

| Veza | Mehanizam |
| --- | --- |
| Korisnik prema parkingu | prijava formom (email i lozinka), sesija, lozinke samo kao BCrypt hash |
| Parking prema PSP-u | zaglavlja `X-Merchant-Id` i `X-Api-Key`, PSP čuva samo SHA-256 hash ključa |
| PSP prema banci | HMAC-SHA256 potpis nad vremenom, metodom, putanjom i telom zahteva (zaglavlja `X-Merchant-Id`, `X-Timestamp`, `X-Signature`), zahtevi stariji od 5 minuta se odbijaju |
| PSP prema parkingu (callback) | bez potpisa, parking ne veruje sadržaju poruke nego sam pita PSP za pravi status |
| Forme za korisnika | CSRF token na svim formama, jedan pokušaj i vremenski rok na bankinoj formi |
| Podaci kartice u banci | PAN samo kao HMAC otisak, CVV se ne čuva nego se računa iz PAN-a, datuma isteka i tajne |
| Tajne | HMAC ključevi i API ključevi iz promenljivih okruženja, u repozitorijumu samo razvojne vrednosti |

Svaki servis ima svoje ime sesijskog kolačića (`PARKING_SESSION`, `PSP_SESSION`, `BANK_SESSION`), jer browser ne razdvaja kolačiće po portu pa bi se sesije međusobno pregazile.

### 1.5 Rokovi i periodični poslovi

| Šta | Vrednost |
| --- | --- |
| Rok linka na banci | 10 minuta |
| Rok transakcije na PSP-u | 15 minuta |
| Rok naloga u parkingu | 20 minuta |
| Svež potpis zahteva ka banci | najviše 5 minuta |
| Slanje callback-a parkingu | proverava se na 10 s, a razmak ponavljanja raste: 10, 20, 40, 80, 160 pa 300 s |
| Provera `PENDING` transakcija kod banke | na 30 s, za transakcije starije od 30 s |
| Istek neotvorenih transakcija na PSP-u | na 60 s |
| Istek neplaćenih transakcija u banci | na 60 s |
| Istek aktivnih sesija u parkingu | na 60 s |

Rokovi se zagnježdavaju: link banke ističe pre transakcije PSP-a, a ona pre naloga u parkingu, pa svaki viši sistem ostaje živ dok niži sigurno ne završi.

### 1.6 Ključne projektne odluke

1. **Izvor istine.** Nijedan sistem ne veruje onome što stigne preko browsera ili neproverene poruke. Parking pita PSP, a PSP pita banku. Adresa `/payment/success?orderId=...` i callback služe samo kao okidač.
2. **Uslovni UPDATE.** Svaka promena statusa je `UPDATE ... WHERE status = očekivani`. Ishod `0` znači da je neko već promenio status, pa dupli klik, kasna potvrda i dva istovremena callback-a ne prave štetu. Dozvoljeni prelazi su dodatno zapisani u enumima.
3. **Idempotentnost.** Isti zahtev poslat više puta daje isti ishod. Ključ je `MERCHANT_ORDER_ID` na PSP-u i par `STAN` i `PSP_TIMESTAMP` u banci, a drugi iznos pod istim ključem daje `409`.
4. **Mrežni poziv van transakcije baze.** Kratka transakcija, pa poziv drugog servisa, pa kratka transakcija. Baza ne drži zaključane redove dok čeka mrežu, a greška drugog servisa ne poništava lokalni upis.
5. **Rezervacija sredstava je jedan SQL.** Provera raspoloživog stanja i povećanje `reserved` dešavaju se atomski, pa dva paralelna plaćanja ne mogu da potroše isti novac.
6. **Jedan pokušaj plaćanja.** Pokušaj na bankinoj formi se troši jednim uslovnim upitom, uz rok važenja linka.
7. **Cena se računa na jednom mestu.** `PriceCalculationService` u parkingu, a isti iznos ide u nalog i PSP-u. Pri potvrdi se proverava da je cena ona koju je korisnik video.
8. **Sesija se aktivira tek posle potvrde.** Do tada nema `start_time` ni `end_time`, pa nedovršeno ili neuspelo plaćanje nikad ne ostavi sesiju koja teče.
9. **Trag promena.** Svaka promena statusa upisuje red u tabelu istorije sa razlogom, a na PSP-u i sa izvorom promene.
10. **Vreme.** Baza čuva UTC, a korisniku se prikazuje beogradsko vreme, po kojem se računa i radno vreme naplate.
