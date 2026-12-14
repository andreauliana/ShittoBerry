# Step 1 e 2: installer per XP e fattibilità

## Hardware (8707v/8707g, serie 8700)

| Voce | Valore |
|---|---|
| CPU | Intel PXA901, 312 MHz |
| RAM / flash | 16 MB / 64 MB |
| Slot scheda | **Nessuno** |
| Schermo | 320x240, 65K colori |
| OS | BlackBerry OS 4.1 |
| Audio out | jack **2.5 mm** (servono adattatore 2.5→3.5 mm), speaker |
| Connettività | Bluetooth 2.0, miniUSB, niente Wi-Fi |

Conseguenze: niente export su scheda (la mia idea iniziale di microSD per l'export non è possibile), l'unica via di uscita dei suoni è il jack, il carico app passa da USB.

## Step 1: cosa installare su XP

| Ordine | Componente | Versione | Note |
|---|---|---|---|
| 1 | Windows XP | **SP3** | Le versioni recenti del Desktop Manager richiedono SP3 |
| 2 | Java JDK | **5.0 (1.5.0_xx), 32 bit** | JDE 4.1 e 4.2 richiedono JDK 5.0; 4.2.1 e 4.3 accettano 5 o 6 |
| 3 | BlackBerry JDE | **4.2.1** | Include i simulatori 8700/8703e/8707/8800 (il 4.1.0 simula solo 7100/7250/7290/7520). Se l'app non parte sul telefono con OS 4.1, ricompila con JDE 4.1.0 (cambia `JDE=` in build.bat) |
| 4 | BlackBerry Desktop Software | 4.x (4.1 o successiva è richiesta per la serie 8700) | Installarlo **prima** di collegare il telefono. Fornisce driver USB e porta COM virtuale |
| 5 | JavaLoader | incluso in JDE (`bin\JavaLoader.exe`) | `javaloader -usb load ShittoBerry.cod` richiede Desktop Manager installato e telefono riconosciuto |

### Dove trovarli (link verificati il 13/12/2026, file non scaricati: controlla dimensione e hash)

| Cosa | Link | Note |
|---|---|---|
| JDK 5.0 update 22 (i586) | https://archive.org/download/Java_5_update_22 | `jdk-1_5_0_22-windows-i586-p.exe`, 53,2 MB. Alternativa: https://archive.org/details/Java-Archive |
| BlackBerry JDE 4.2.1 | https://archive.lunar-project.org/BlackBerry%20OS/Development/JDE/BlackBerry_JDE_4.2.1.exe | 99,5 MB. Non è su archive.org: mirror della community Lunar Project. Stessa cartella: JDE 4.1.0 (84,0 MB), 4.2.0, 4.3.0, 4.5.0 |
| BlackBerry Desktop Software 4.3 e 4.5 | https://archive.lunar-project.org/BlackBerry%20OS/Flashing%20&%20Desktop%20Software/BlackBerry%20Desktop%20Software/ | Cartelle "4.3" e "4.5" (più la 4.0 da CD). Contenuti e dimensioni non ispezionati |
| Desktop Software, CD su archive.org | https://archive.org/details/blackberry-desktop-software_202108 | ISO 170,7 MB, versione non dichiarata |
| | https://archive.org/details/blackberry-desktop-software-2004-rim-cd | CD 2004, probabilmente troppo vecchio per la serie 8700 |
| | https://archive.org/details/bb-user-tools | CD 2008, 532,7 MB |

Ordine consigliato: XP SP3, JDK 5u22, JDE 4.2.1, Desktop Software 4.x. Se la 4.5 non riconosce il telefono prova la 4.3.
Scarica tutto sul Mac e porta i file su XP con chiavetta USB. I file del mirror Lunar non sono ufficiali: scansionali prima dell'uso.

### Alternativa di caricamento

- **Barry** (`bjavaloader load ShittoBerry.cod`) su Linux, con sintassi quasi identica a JavaLoader. Utile solo per caricare. Per compilare serve comunque `rapc.jar` e `net_rim_api.jar` copiati dal JDE.
- OTA (file `.jad` + `.cod` su un web server) non è praticabile senza connessione dati.

## Step 2: fattibilità

| Verifica | Esito |
|---|---|
| Motore DSP a soli interi | **Verificato** su desktop: 8 engine, 3000 render casuali senza errori, header WAV corretto, picco ≤ 32767, intonazione entro 15 cent su C2, C4 e C6 per tutti gli engine tonali |
| Memoria | 0.7 s = 15 KB, 4.1 s = 90 KB. Con 16 MB è largamente sufficiente anche con una cache di decine di suoni |
| API usate | Solo UI, `Player` MMAPI e `VolumeControl`. Non sono API a firma obbligatoria, quindi l'app non firmata dovrebbe partire (**da confermare su device**: se compare `attempts to access a secure API` fermati e dimmi il modulo) |
| Compilazione | Controllata solo contro stub miei delle API RIM: verifica la coerenza interna, non le firme reali del JDE |
| Velocità CPU | **Non verificabile qui.** Stima prudente 0.1-1 s di render per il suono di default (0.7 s). Il valore vero è `render` nella riga di stato |
| Latenza audio | **Non verificabile qui.** Creare un `Player` a ogni nota può costare centinaia di ms. Il valore è `start` nella riga di stato |
| Formato audio | WAV PCM 16 bit mono **16000 Hz** (11025 Hz non compare nell elenco WAV documentato: 8, 16, 22.05, 32, 44.1, 48 kHz; 8 e 16 bit). Se il telefono lo rifiuta, la riga di stato mostra `AUDIO ERR`: prova `RATE = 8000` in `Synth.java`. La risoluzione reale del DAC non è documentata: BITS serve a decidere a orecchio |

### Criteri dopo la prima prova

| Misura | Esito |
|---|---|
| `render` < durata del suono | Va bene così |
| `render` 1-3x la durata | Ridurre LENGTH o passare a 8000 Hz |
| `start` > 300 ms | Aggiungere la cache di Player (v2) |
| `AUDIO ERR` | Cambio formato |
