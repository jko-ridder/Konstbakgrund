# Integritetspolicy — Konstbakgrund (beta)

Senast uppdaterad: 26 december 2026

## Utvecklare och kontakt

Den här policyn gäller appen Konstbakgrund. Integritetsfrågor: [konstbakgrund@gmail.com](mailto:konstbakgrund@gmail.com).

## Data som appen sparar

Konstbakgrund har inga användarkonton, annonser eller analysverktyg och utvecklaren driver ingen egen server. Appen sparar lokalt dina utseende- och bakgrundsinställningar, valda museisamlingar, inställningarna för automatisk daglig uppdatering och notiser, vald tid för notiser, dina specialdagar och personliga dagar, de senaste konstverkstitlarna samt metadata och förhandsbilder för historik och favoriter. Uppgifterna används för att visa appen och widgeten, återställa tidigare bakgrunder, skicka påminnelser och undvika att slumpfunktionen väljer nyligen visade verk.

Androids säkerhetskopiering kan hantera appdata enligt enhetens och kontots backupinställningar.

## Nätverksförfrågningar

När du hämtar konst, och dagligen när automatisk uppdatering eller daglig notis är på, ansluter appen direkt till:

- Cleveland Museum of Art (openaccess-api.clevelandart.org) för konstverksmetadata och bilder.
- The Metropolitan Museum of Art (collectionapi.metmuseum.org och dess bildservrar) för konstverksmetadata och bilder.
- Wikimedia Commons (commons.wikimedia.org och dess bildservrar) för Nationalmuseums målningar och deras licensmetadata.

Dessa tjänster tar emot förfrågan från din enhet och kan behandla IP-adress, tidpunkt och tekniska uppgifter om förfrågan enligt sina egna villkor och integritetspolicyer. Appen skickar inte namn, e-postadress, kontouppgifter eller annons-ID till dessa tjänster.

## Uppdateringar

När du själv väljer att söka efter uppdateringar ansluter appen till GitHub (api.github.com) för att läsa information om publicerade versioner. Om du väljer att ladda ner en uppdatering hämtas APK-filen från GitHub. Inga kontouppgifter eller enhetsuppgifter skickas av appen i samband med detta.

## Linux-synk

Om du själv slår på Linux-synk sparar appen aktuell bild och metadata i appens bildmapp på enheten: `Android/data/com.example.konstbakgrund/files/Pictures/Konstbakgrund/`. Filerna finns kvar lokalt och skickas inte automatiskt av appen. Ett separat skript på datorn kan läsa dem via USB/ADB eller en synkad mapp som du själv konfigurerar.

## Lagring och radering

Appens lokala inställningar och konstinformation ligger kvar tills du ändrar dem, rensar appens lagring eller avinstallerar appen. Android-säkerhetskopior hanteras separat av enhetens backupinställningar. Loggar hos museernas och GitHubs tjänster hanteras av respektive tjänst enligt deras egna policyer.

## Kontakt

Kontakta [konstbakgrund@gmail.com](mailto:konstbakgrund@gmail.com) vid frågor om integritet eller appens datahantering.

---

**Publicering:** Innan Play Store-lansering ska den här texten publiceras som en vanlig, offentligt åtkomlig webbsida (inte bara som en fil eller PDF) och dess URL läggas in i Play Console. Fyll även i Play Consoles Data safety-formulär utifrån appens faktiska nätverksförfrågningar och eventuella SDK:er.
