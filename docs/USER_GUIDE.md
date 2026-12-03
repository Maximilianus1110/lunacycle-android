# LunaCycle Benutzerhandbuch / User Guide

Dieses Handbuch beschreibt die Nutzung von **LunaCycle** (`de.lunacycle.app`) auf Basis der aktuellen Implementierung.

---

## 1. APK-Installation (Sideloading)

1. Lade die aktuelle [`LunaCycle.apk`](https://github.com/Maximilianus1110/lunacycle-android/releases/latest/download/LunaCycle.apk) auf dein Android-Gerät (Android 8.0 / API 26 oder neuer).
2. Öffne die heruntergeladene `.apk`-Datei in deinem Dateimanager oder Browser.
3. Bestätige ggf. die Android-Sicherheitsabfrage *„Installation aus dieser Quelle zulassen“*.
4. Optional kannst du die Integrität vorab mit der Datei `LunaCycle.apk.sha256` vom selben GitHub-Release prüfen (`sha256sum -c LunaCycle.apk.sha256`).

### App aktualisieren

Lade einfach die neueste `LunaCycle.apk` über denselben Link herunter und installiere sie — Android bietet **„Aktualisieren“** an, deine Daten bleiben erhalten. Möglich ist das, weil jeder Build mit demselben Release-Schlüssel signiert ist und einen höheren `versionCode` erhält.

*Einmaliger Sonderfall:* War noch eine ältere, debug-signierte Version installiert, meldet Android „App nicht installiert / Paket steht in Konflikt“. Sichere dann zuerst deine Daten per JSON-Backup (Abschnitt 7), deinstalliere die alte Version, installiere die neue und importiere das Backup.

---

## 2. Erster Start & Onboarding

Beim ersten App-Start führt dich ein 5-schrittiges Onboarding durch die Einrichtung:
1. **Willkommen & Offline-Versprechen:** Information über die 100-%-Offline-Architektur ohne Internet-Berechtigung.
2. **Medizinischer & Verhütungshinweis:** Pflichtbestätigung, dass LunaCycle ein Zyklustagebuch und **kein Medizinprodukt bzw. Verhütungsmittel** ist.
3. **Tracking-Fokus:**
   - *Allgemeines Zyklus-Tracking*: Periode, Symptome, Stimmungen und Prognosen.
   - *Fruchtbarkeit & NFP* oder *Kinderwunsch*: Aktiviert zusätzlich die NFP-Felder (Basaltemperatur, Zervixschleim, LH- & Schwangerschaftstests) im Tages-Log und die BBT-Kurve in den Einblicken.
4. **Zyklusprofil:** Optionales Datum des ersten Tages deiner letzten Periode sowie Basiswerte für Zykluslänge (`15–60` Tage), Periodendauer (`1–14` Tage) und Lutealphase (`9–18` Tage) — oder ein Klick auf *„Weiß nicht / Standard (28 / 5 / 14)“*.
5. **Sprache & Erinnerungen:** Wahl zwischen `System`, `Deutsch` und `English` sowie optionales Aktivieren der Perioden-Erinnerung (2 Tage vor Prognose; ab Android 13 erfolgt eine Systemabfrage für `POST_NOTIFICATIONS`).

---

## 3. Heute-Dashboard

- **Botanische Stimmungskarte:** Zeigt eine Illustration passend zur aktuellen Zyklusphase (Mondsichel mit Tropfen, aufkeimender Salbeizweig, blühende Blüte, goldener Erntezweig), deinen Zyklustag (`ZT N`) in großer Serifenschrift, die Phase (*Menstruation*, *Follikelphase*, *Eisprungphase*, *Lutealphase*), ein Fortschrittsband und einen kurzen poetischen Tagesbegleiter („Innerer Winter/Frühling/Sommer/Herbst“).
- **Monatskalender direkt auf der Startseite:** Die Karte *„Dein Monat im Blick“* zeigt den aktuellen Monat mit denselben Markierungen wie die Kalenderansicht. Mit den Pfeilen wechselst du den Monat; ein Tipp auf einen Tag öffnet das Tages-Detail-Sheet (Periodentag markieren oder Tages-Log öffnen). *„Großer Kalender“* springt zum Kalender-Tab mit Legende und Mehrtages-Bearbeitung.
- **Prognose & Konfidenz:** Zeigt die verbleibenden Tage bis zur erwarteten Periode (bzw. *„X Tage überfällig“* ohne negative Werte), das geschätzte fruchtbare Fenster, das Eisprung-Datum (mit Bestätigung bei erkanntem BBT-Anstieg oder LH-Peak) sowie die statistische Sicherheit.
- **1-Tap Perioden-Button:** *„Periode gestartet“* / *„Periode beendet“* protokolliert den heutigen Tag mit sofortiger *„Rückgängig“*-Option in der Snackbar.
- **Diskreter Startbildschirm:** Über das Augensymbol oben rechts (oder in den Einstellungen) werden explizite Zyklusbegriffe auf dem Heute-Bildschirm ausgeblendet, bis du auf die Karte tippst.

---

## 4. Kalenderansicht & Periodenbearbeitung

- **Navigation & konstante Größe:** Wische horizontal zwischen Monaten oder nutze die Pfeile, den **„Heute“**-Button sowie die Monats-/Jahresauswahl durch Tippen auf den Monatstitel. Der Monatskalender behält über alle 4-, 5- und 6-Wochen-Monate hinweg eine konstante Höhe.
- **Legende & ZT-Overlay:** Direkt **unter dem Kalender** findest du den *„Legende“*-Button mit allen Farb- und Rahmen-Codes (erfasste Periode, prognostizierte Periode, fruchtbares Fenster, Eisprung, Heute). In den Einstellungen lässt sich zusätzlich das Zyklustag-Overlay (`ZT N`) in den Zellen einschalten.
- **Nahtloser Tagesbereich mit Wisch-Tageswechsel:** Die Tagesdetails stehen standardmäßig direkt nahtlos unter dem Kalender. Ein Tipp auf einen Kalendertag zeigt ihn sofort unten an — und durch horizontales Wischen (oder die Pfeile) im unteren Tagesbereich blätterst du direkt Tag für Tag weiter (bei Monatsgrenzen wechselt der Kalender oben automatisch mit). Vergangene und heutige Tage lassen sich dort direkt als Periodentag markieren oder im Tages-Log öffnen; zukünftige Daten zeigen lediglich die statistische Prognose.
- **Mehrtages-Bearbeitung:** Über *„Perioden bearbeiten“* kannst du mehrere Tage eines Monats hintereinander antippen und gesammelt speichern.

---

## 5. Tages-Log & NFP-Erfassung

Im Tages-Log (`DailyLogSheet`) erfasst du pro Tag schnell und aufgeräumt:
- **Blutung (1–5):** Einfache 1–5-Skala (`1` = Schmierblutung, `2` = Leicht, `3` = Mittel, `4` = Stark, `5` = Sehr stark) — genauso kompakt wie das Energielevel. *Wichtig:* Stufe `1` (`Schmierblutung`) wird dokumentiert, startet aber **keinen neuen Zyklus** (`FlowIntensity.isMenstrualFlow == false`).
- **Einklappbare Bereiche:** Umfangreiche Bereiche wie **Körperliche Symptome & Schmerz** (12 Beschwerden + Schmerz-Slider `0–10`), **Stimmung & Energie** (7 Stimmungen + Energielevel `1–5`), **Fruchtbarkeit & NFP** (Zervixschleim, Basaltemperatur `34.00–42.00 °C` bzw. `93.00–107.60 °F` inkl. *„Gestörte Messung“*, LH- & Schwangerschaftstest) sowie **Intimität, Pille & Medikamente** sind standardmäßig eingeklappt und zeigen bei Bedarf per Badge, wie viele Punkte aktiv sind.
- **Notizen & Komfort:** Freitext bis `2000` Zeichen, *„Wie gestern“* (übernimmt Nicht-Blutungs-Felder vom Vortag) und *„Eintrag löschen“* mit Sicherheitsabfrage.

---

## 6. Einblicke, Verlauf & Zykluswissen

- **Einblicke:** Durchschnittliche Zyklus- und Periodenlänge, Regelmäßigkeits-Status, Zyklus-/Periodentrend-Diagramm mit `21–35`-Tage-Referenzband, BBT-Kurve mit Hilfslinie (Coverline) sowie Symptom-/Stimmungs-Häufigkeiten nach Phase.
- **Verlauf & Suche:** Volltextsuche über Notizen/Symptome/Stimmungen, Symptom-Filterchips, Zyklus-Zeitachse mit Ausreißer-Markierung sowie manuelles Hinzufügen, Bearbeiten und Löschen von Perioden-Episoden.
- **Zykluswissen:** In den *Einstellungen → Zykluswissen-Ratgeber* findest du jederzeit offline kompakte Erklärungen zu Zyklusphasen, fruchtbarem Fenster, NFP-Regeln, Prognosegrenzen und ärztlichen Warnzeichen.

---

## 7. Datenschutz, PIN-Sperre, Backup & Zurücksetzen

- **PIN & Biometrie:** Lege in den Einstellungen eine 4–6-stellige PIN fest, wähle den Sperr-Timeout (*Sofort*, *1 Minute*, *5 Minuten*) und aktiviere optional Fingerabdruck/Gesichtserkennung. Bei 5 Fehlversuchen greift eine 30-Sekunden-Sperre.
- **Screenshots blockieren (`FLAG_SECURE`):** Verhindert Screenshots und maskiert den App-Inhalt in der Android-App-Übersicht.
- **JSON-Backup (SAF):** Exportiere alle Zyklen, Tages-Logs und Einstellungen über den Android-Dateidialog — optional mit Passwort per AES-256-GCM verschlüsselt. Beim Import wählst du nach einer Vorschau zwischen *Ersetzen* und *Zusammenführen (Merge)*.
- **Darstellung:** Hell/Dunkel/System-Design. *Dynamische Farben* (Material You, ab Android 12) sind standardmäßig deaktiviert, damit die warme botanische Farbpalette erhalten bleibt, und lassen sich unter *Einstellungen → Darstellung* einschalten.
- **CSV-Export:** Erstellt eine UTF-8-BOM-CSV-Datei (kompatibel mit Excel/LibreOffice) als Übersicht für Arztbesuche.
- **Alle Daten löschen:** Löscht nach doppelter Bestätigung lokal alle Datenbankeinträge, Einstellungen, Erinnerungs-Jobs und die PIN.
