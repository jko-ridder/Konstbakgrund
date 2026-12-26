# Konstbakgrund

Android-app (Kotlin + Jetpack Compose) som sätter ett nytt konstverk som bakgrund och kan visa en daglig notis om dagens verk. Konst hämtas från Cleveland Museum of Art, The Metropolitan Museum of Art och Nationalmuseum (via Wikimedia Commons).

## Funktioner

- Introduktion i fyra steg vid start (går att visa igen under Om) med val av teman, museisamlingar, bakgrund och notis.
- Manuellt val, slumpat verk och dagligt verk med deterministiskt urval per datum.
- Välj vilka museisamlingar som ska användas (Cleveland Museum of Art, The Metropolitan Museum of Art och Nationalmuseum) – alla valda samlingar används automatiskt.
- Automatisk daglig uppdatering via WorkManager med återhämtning efter omstart och nätverksbortfall.
- Daglig notis med valfri tid, oberoende av automatisk bakgrundsändring; tryck öppnar dagens konstverk.
- Inställningar uppdelade i kategorier (utseende, museisamlingar, bakgrund & format, notiser, smak, specialdagar, Linux-synk, uppdateringar, om & diagnostik) med **Spara ändringar** per kategori.
- Bakgrunds- och notisalternativ: tema, mål (hem/lås), bred bild, bildformat, smakpreferenser och specialdagar/personliga dagar.
- Förhandsvisning där du kan välja bred bakgrund, beskärningsfokus, hela verket-läge (mot en suddig, mörk glasbakgrund) och mörk skuggning innan bakgrunden sätts.
- Galleri (upp till 9 förslag), historik (senaste 30) och permanenta favoriter.
- Högupplösta Nationalmuseum-bilder via Wikimedia Commons (begär 3840 px rendering; lågupplösta original filtreras bort).
- Konstverksdetaljer med metadata, licens, tillskrivning och länk till museet.
- In-app-uppdatering via GitHub Releases (användaren söker och godkänner installation).
- Linux-synk: export till appens bildmapp + skript för skrivbordsbakgrund, se [linux/README.md](linux/README.md).

Befintliga SharedPreferences-nycklar och äldre historikdata behålls vid uppgradering.

## Bygg och testa

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

## Publicera uppdateringar

Appen söker uppdateringar via GitHub Releases för `jko-ridder/Konstbakgrund`. Repot måste vara **publikt** och releasen får inte vara en draft; annars får appen HTTP 404. En publicerad release måste dessutom innehålla en `.apk`-fil. Appen väljer helst en APK vars filnamn innehåller `Konstbakgrund` och versionen.

1. Höj `versionCode` och `versionName` i `app/build.gradle.kts`.
2. Bygg en signerad release-APK:

   ```bash
   ./gradlew assembleRelease
   ```

   APK:n hamnar i `app/build/outputs/apk/release/app-release.apk`. Utan egen nyckel signeras den med den lokala debug-nyckeln så att den kan uppdatera en befintlig debug-installation på samma dator. För en fast release-nyckel, skapa `keystore.properties` i projektroten (ignoreras av git) med `storeFile`, `storePassword`, `keyAlias` och `keyPassword`, eller sätt motsvarande `KONSTBAKGRUND_KEYSTORE`, `KONSTBAKGRUND_KEYSTORE_PASSWORD`, `KONSTBAKGRUND_KEY_ALIAS` och `KONSTBAKGRUND_KEY_PASSWORD`.
3. Skapa en **publicerad** GitHub-release med en tagg som matchar `versionName`, till exempel `v0.3.0-beta04`, och ladda upp APK:n som release-asset.
4. Öppna **Inställningar → Uppdateringar** i en äldre installerad version och tryck på **Sök efter uppdatering**. Appen kontrollerar att den nedladdade APK:n är en nyare version av samma app innan installationsdialogen öppnas.

Android godkänner bara en uppdatering som är signerad med samma nyckel som den installerade appen. Byt därför inte signeringsnyckel mellan releaser utan att räkna med att användarna måste installera om appen.

## Integritet

Se [PRIVACY_POLICY.md](PRIVACY_POLICY.md) och [PRIVACY_POLICY.html](PRIVACY_POLICY.html).
