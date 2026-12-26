# Google Play Data safety – arbetsunderlag (beta)

Det här är en inventering av appens beteende, inte ett färdigifyllt Play Console-formulär. Svara i Play Console efter att ha granskat varje datafält som formuläret visar.

## Vad appen gör

- Inga konton, annonser, analytics-SDK:er eller egen server.
- Appen sparar inställningar, specialdagar, nyligen visade konstverkstitlar, senaste verkets metadata, förhandsbilder och historik/favoriter på enheten.
- Appen skickar direkt HTTPS-förfrågningar till Cleveland Museum of Art, The Metropolitan Museum of Art och Wikimedia Commons (för Nationalmuseums målningar) samt deras bildservrar för att hämta metadata och bilder, både vid manuella hämtningar och dagligen när automatisk uppdatering eller daglig notis är aktiverad.
- När användaren själv söker uppdateringar kontaktas GitHub API och vid nedladdning GitHubs release-filer. Ingen automatisk uppdateringskontroll sker i bakgrunden.
- Om användaren slår på Linux-synk skrivs bild och metadata till appens externa bildmapp. Inget skickas automatiskt av appen; eventuell överföring sker via ADB eller en synkroniseringsapp som användaren själv konfigurerar.
- Dessa externa tjänster tar emot nätverksanrop från användarens enhet och kan se IP-adress och teknisk anropsmetadata. Deras hantering styrs av respektive tjänsts policy.
- Androids backupinställning kan hantera appens lokala data.

## Behörigheter

- `INTERNET`: hämta konst och uppdateringar.
- `POST_NOTIFICATIONS` (Android 13+): daglig notis, frågas bara när användaren slår på notiser.
- `SET_WALLPAPER` / `SET_WALLPAPER_HINTS`: sätta bakgrund.
- `RECEIVE_BOOT_COMPLETED`: återschemalägga WorkManager-jobb efter omstart.
- `REQUEST_INSTALL_PACKAGES`: installera APK som användaren själv har laddat ner via appens uppdateringsknapp. Android visar systemets installationsdialog och användaren måste godkänna installation från appen.

## Granska i Play Console

- Bekräfta om IP-adress/anslutningsmetadata som tjänsterna tar emot ska deklareras som data som appen delar enligt formulärets aktuella definitioner.
- Bekräfta vilka uppgifter Android Auto Backup omfattar och hur Play-formuläret behandlar systembackup.
- `REQUEST_INSTALL_PACKAGES` kan kräva särskild granskning/deklaration beroende på Play-policy. Om in-app-uppdatering inte ska publiceras via Play kan funktionen och behörigheten tas bort eller begränsas.
- Ange datainsamling och delning korrekt för varje datafält som Play Console efterfrågar. Ta med alla bibliotek/SDK:er om nya sådana läggs till.
- Se till att svaren stämmer med den publicerade integritetspolicyn och appens faktiska beteende.
