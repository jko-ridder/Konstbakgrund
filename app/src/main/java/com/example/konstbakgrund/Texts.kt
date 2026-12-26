package com.example.konstbakgrund

internal val PRIVACY_POLICY_TEXT = """
Integritetspolicy — Konstbakgrund (beta)
Senast uppdaterad: 26 december 2026

Appen har inga konton, annonser eller analysverktyg och vi driver ingen egen server.

Data som sparas på enheten
Appen sparar dina utseende- och bakgrundsinställningar, valda museisamlingar, inställningarna för automatisk daglig uppdatering och notiser, dina specialdagar, de senaste konstverkstitlarna samt metadata och förhandsbilder för historik och favoriter. Uppgifterna används bara för att visa appen och widgeten, återställa tidigare bakgrunder och undvika upprepade slumpbilder. De finns i appens lokala lagring. Androids säkerhetskopiering kan hantera appdata enligt enhetens och kontots backupinställningar.

Linux-synk
Om du själv slår på Linux-synk sparar appen aktuell bild och tillhörande metadata i appens bildmapp på enheten (Android/data/com.example.konstbakgrund/files/Pictures/Konstbakgrund). Filerna stannar på enheten och skickas inte automatiskt någonstans. Ett separat skript på datorn kan läsa dem via USB/ADB eller en synkad mapp som du själv har konfigurerat.

När appen hämtar konst
När du hämtar konst, och dagligen när automatisk uppdatering är på, ansluter appen direkt till Cleveland Museum of Art, The Metropolitan Museum of Art och Wikimedia Commons (för Nationalmuseums målningar) för att hämta publika konstverksdata och bilder. Dessa tjänster tar emot nätverksförfrågan från din enhet och kan behandla IP-adress, tidpunkt och tekniska uppgifter enligt sina egna villkor och integritetspolicyer. Appen skickar inte namn, e-postadress, konto eller annons-ID till dessa tjänster.

Uppdateringar
När du själv väljer att söka efter uppdateringar ansluter appen till GitHub för att läsa information om publicerade versioner. Om du väljer att ladda ner en uppdatering hämtas APK-filen från GitHub. Inga uppgifter om din enhet skickas av appen i samband med detta.

Lagring och radering
Appens lokala inställningar och konstinformation ligger kvar tills du ändrar dem, rensar appens lagring eller avinstallerar appen. Android-säkerhetskopior hanteras separat av enhetens backupinställningar.

Kontakt
Integritetsfrågor: konstbakgrund@gmail.com
""".trimIndent()
