# Prerequisiti (da avere prima di partire)

Link trovati e controllati il 13/12/2026. I file **non sono stati scaricati né provati su un XP reale**: annota dimensione e hash di ciò che scarichi (colonna "Verifica"). Nessun componente risulta richiedere XP Professional; XP Home SP3 dovrebbe andare.

## 0. Controlli sulle due macchine

| Controllo | Come | Atteso |
|---|---|---|
| XP: edizione e service pack | Start > Esegui > `winver` | Home, Service Pack 3 (versione 5.1.2600) |
| XP: lingua | Pannello di controllo > Opzioni internazionali | Serve per scegliere la lingua giusta di SP3 (ITA o ENU) |
| XP: architettura | Tasto destro su Risorse del computer > Proprietà | **32 bit (x86)**. Tutti gli installer sotto sono 32 bit |
| Mac (solo per scaricare) | Intel, macOS Monterey | Non esegue nulla di questo: serve solo a scaricare e copiare i file |
| Pendrive | Formattata **FAT32** | XP non legge exFAT. Nessun file supera 4 GB |
| Telefono | Batteria carica, cavo USB mini direttamente al PC (non hub) | |

## 1. Installer per XP Home SP3

| # | Componente | Link diretto | Dimensione | Note |
|---|---|---|---|---|
| 1 | Windows XP SP3 (solo se `winver` non dice SP3) | Catalogo Microsoft Update: https://www.catalog.update.microsoft.com/Search.aspx?q=KB936929 | circa 316 MB | File `WindowsXP-KB936929-SP3-x86-ENU.exe` (o lingua ITA). Il catalogo può non funzionare con browser vecchi: scaricalo dal Mac |
| 2 | JDK 5.0 update 22, i586 | https://archive.org/download/Java_5_update_22/jdk-1_5_0_22-windows-i586-p.exe | 53,2 MB | Nome file dedotto dall'elenco della cartella: se dà 404 apri https://archive.org/download/Java_5_update_22 |
| 3 | BlackBerry JDE 4.2.1 | https://archive.lunar-project.org/BlackBerry%20OS/Development/JDE/BlackBerry_JDE_4.2.1.exe | 99,5 MB | Mirror non ufficiale. Fallback: `BlackBerry_JDE_4.1.0.exe` (84,0 MB) nella stessa cartella |
| 4 | BlackBerry Desktop Manager 4.5 (senza Media Manager) | https://archive.lunar-project.org/BlackBerry%20OS/Flashing%20&%20Desktop%20Software/BlackBerry%20Desktop%20Software/BlackBerry%20Desktop%20Software%204.5/BlackBerry_DesktopManager_4.50_b017_eng_nomedia.exe | 63,2 MB | Prima scelta: più leggero (la versione 4.5 è citata funzionante con XP SP3 in un forum). Dovrebbe installare i driver USB RIM |
| 4b | Desktop Manager 4.3 (alternativa) | https://archive.lunar-project.org/BlackBerry%20OS/Flashing%20&%20Desktop%20Software/BlackBerry%20Desktop%20Software/BlackBerry%20Desktop%20Software%204.3/430_b23_multilanguage.exe | 245,0 MB | Se la 4.5 non vede il telefono |
| 5 | Altre versioni 4.x (opzionale) | CD su https://archive.org/details/blackberry-desktop-software_202108 (170,7 MB) e https://archive.org/details/bb-user-tools (532,7 MB) | | Versioni non dichiarate: contenuto da controllare |

Il JavaLoader (`JavaLoader.exe`) è dentro il JDE (cartella `bin`). Non serve scaricarlo a parte.

## 2. Come parla il PC con il telefono

- Il canale è **USB con il driver RIM** (`rimusb`), installato dal Desktop Manager. JavaLoader lo usa con `-usb`.
- La **modalità "memoria di massa"** (il telefono come chiavetta) è legata alla scheda microSD: il 8707 non ha slot, quindi qui non c'è. Se Windows lo vede come "USB Mass Storage" e il Desktop Manager non lo vede, è un problema noto da risolvere disattivando la modalità e rimuovendo quel dispositivo da Gestione periferiche (procedura da una scheda tecnica RIM riportata su un forum).
- Non c'è un modo di montarlo come disco o come "remote device" per copiare file: l'app si carica solo con JavaLoader o dal Desktop Manager (Application Loader).
- Sintomi tipici: il Desktop Manager vede il telefono solo dopo qualche tentativo, oppure "USB charging current is insufficient" (porta senza alimentazione sufficiente, usa una porta posteriore o diretta).

## 3. Ordine di installazione

1. Copia tutti i file su pendrive FAT32 dal Mac
2. XP: verifica SP3 (`winver`), altrimenti installa SP3 e riavvia
3. JDK 5u22, poi JDE 4.2.1
4. Desktop Manager (**prima** di collegare il telefono), riavvia se richiesto
5. Collega il telefono: il Desktop Manager deve mostrare il PIN
6. Estrai lo zip del progetto in `C:\ShittoBerry`, esegui `build.bat` e poi `load.bat`
7. Sul telefono: icona **ShittoBerry**, poi tasto **P** (probe) e annota i tempi

## 4. Se qualcosa non va

| Sintomo | Prova |
|---|---|
| `build.bat`: "JDE not found" | correggi `JDE=` in `build.bat` e `load.bat` |
| `rapc` dà errore sul file `.rapc` | apri `JDE.exe`, nuovo workspace e progetto, aggiungi i 4 file di `src\sg`, tipo CLDC Application, F7 compila, F5 simulatore |
| JDE non parte | JDK 5 a 32 bit? percorso `jdk1.5.0_22` corretto? |
| Desktop Manager non vede il telefono | altra porta USB, versione 4.3, riavvio, togli e rimetti la batteria del telefono |
| "attempts to access a secure API" | l'app richiede la firma RIM: annota il testo esatto |
| `AUDIO ERR` | in `Synth.java` metti `RATE = 8000` e ricompila |

I `.md` si leggono con WordPad (il Blocco note di XP non gestisce i ritorni a capo Unix). La riga `MIDlet-1=ShittoBerry,,` di `ShittoBerry.rapc` è dedotta da esempi di altri progetti, non verificata.
