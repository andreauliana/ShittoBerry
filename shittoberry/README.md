# ShittoBerry v1

Generatore di suoni lo-fi per BlackBerry 8700 series (8707, BBOS 4.1). Si suona con la QWERTY, l'uscita jack va in un campionatore.
Compilato con JDE 4.1.0 su Windows XP. Installata sull'8707 (OS 4.1.0.377) il 15/12/2026: con JDE 4.2.1 non partiva (vedi `docs/RICERCA-FATTIBILITA.md`).

## Cartella

| Percorso | Contenuto |
|---|---|
| `src/sg/Synth.java` | Motore DSP a soli interi, restituisce un WAV completo. Gira anche su JVM desktop |
| `src/sg/SynthScreen.java` | UI 320x240, tastiera, scope della forma d'onda |
| `src/sg/AudioOut.java` | Sceglie e cambia l'uscita audio (tasto DEL) |
| `src/sg/MmapiSound.java` | Uscita WAV via MMAPI (`audio/x-wav`): suona il synth vero |
| `src/sg/AlertSound.java`, `src/sg/Tones.java` | Uscite MIDI e TONE via API RIM `Alert` (senza MMAPI) |
| `src/sg/ShittoBerry.java` | Entry point |
| `ShittoBerry.rapc`, `build.bat`, `load.bat` | Build e caricamento su XP |
| `test/` | Test desktop del motore (`run-tests.sh`) |
| `docs/` | Ricerca, fattibilità, architettura, possibilità lo-fi |

## Installazione su XP (ordine)

1. Windows XP **SP3**
2. JDK 5.0 a 32 bit (per JDE 4.1)
3. BlackBerry JDE **4.2.1** (ha il simulatore 8707; fallback 4.1.0)
4. BlackBerry Desktop Software 4.x (per i driver USB e la connessione)

Elenco completo: `docs/PREREQUISITI.md`. Ricerca: `docs/RICERCA-FATTIBILITA.md`.

## JDE: usa la 4.1.0

L'8707 ha OS **4.1.0.377** (Opzioni → Info). Un `.cod` compilato con un JDE più nuovo dell'OS non parte:
con JDE 4.2.1 il telefono dà `Class 'javax.microedition.media.Player' not found`. `build.bat` e `load.bat` puntano a JDE 4.1.0.
Se anche con 4.1.0 compare lo stesso errore, usa `build.bat lite` (niente MMAPI, solo MIDI e TONE).

L'app non deve usare API che richiedono la firma RIM (i server di firma non esistono più). Su OS 4.1 `net.rim.device.api.system.Display` la richiede (chiave RRT): si usano `getWidth()`/`getHeight()` dello schermo. Per controllare una nuova API: `sign-test.bat` (un `.cod` di prova per API, `NEEDS SIGNATURE` se rapc scrive il `.csl`).

## Uscite audio

| Nome | API | Suono |
|---|---|---|
| `WAV` | MMAPI `Player` | il synth vero (render WAV), predefinita se c'è MMAPI |
| `MIDI` | `Alert.startMIDI` | sintetizzatore suonerie: accordi veri, timbro per engine (General MIDI), vibrato |
| `TONE` | `Alert.startAudio` | una voce a onda quadra; engine e LFO diventano movimento di pitch (noise, zap, trillo, vibrato) |

L'uscita attiva è scritta in alto a destra. Se la riga di stato mostra `WAV ERR ...`, premi `DEL` e prova MIDI.

## Build e carico (cmd su XP, dentro la cartella del progetto)

```
build.bat
load.bat
```

`build.bat` produce `ShittoBerry.cod`, `load.bat` lo carica via USB con `javaloader -usb load`.
Se `rapc` da riga di comando dà problemi: apri `JDE.exe`, nuovo workspace e progetto, aggiungi i 4 file di `src\sg`, tipo progetto *CLDC Application*, F7 per compilare, F5 per il simulatore.

## Tasti

| Tasto | Funzione |
|---|---|
| `A S D F G H J K L` | Note bianche (C..D) |
| `W E T Y U O P` | Note nere |
| `Z` / `X` | Ottava -/+ |
| `C` / `V` | Parametro precedente/successivo |
| `B` / `N` | Valore -/+ (passo 5, ENGINE passo 1) |
| Wheel (rotazione) | Valore ±1 |
| Wheel (click) | SPACE a tre passi: 5% aria → 50% ambient → 95% estremo, e risuona |
| `Invio` | Rigioca l'ultima nota |
| `Spazio` | HOLD: suono in loop, per campionare toni lunghi |
| `Q` | Stop |
| `R` | Preset casuale |
| `I` | Reset parametri |
| `DEL` | Cambia uscita audio: WAV → MIDI → TONE |
| `ALT+P` | Probe: RAM, uscite audio, tempi di render |
| `Esc` | Esci |

Riga di stato: `render Xms  start Yms  ZKB`. **Questi due tempi sono il dato decisivo**: mandameli dopo la prima prova.

## Come si usa (v1.4)

1. **Anteprima**: scegli il preset dalla prima riga della lista (PRESET, con `B`/`N` o la rotella) o con `M`, premi un tasto nota. Compare la barra `RENDER n%`, poi senti l'accordo o la progressione nella tonalità del tasto (C = Do, G = Sol). `ENTER` lo risuona subito senza ricalcolo.
2. **Dadi**: con PLAY su `DICE` ogni tasto tira una progressione nuova di 4 accordi (la riga di stato la scrive, es. `DICE I-VI-IV-VII`); `ENTER` ripete la stessa.
3. **GEN** (`ALT+G`, il tasto `/`): va avanti da solo, nota dopo nota (o accordo dopo accordo) con il modo scelto in PLAY, finché non premi `Q` o di nuovo `ALT+G`. Ogni passo suona come loop continuo finché il successivo non è pronto, quindi non ci sono silenzi anche se il calcolo è lento; i cambi cadono sui mezzi battiti a 85 BPM. Evita di tornare sulle ultime 3 note (meno del 2% di ritorni nei test).
4. **Rotella**: gira = cambia il valore selezionato; click = SPACE a tre passi, 5% (aria) → 50% (ambient) → 95% (estremo), e risuona.

In basso c'è sempre l'aiuto: a sinistra i tasti principali (`C V` lista, `B N` valore, `Z X` ottava, `M` preset, `SPACE` loop, `Q` stop), a destra a parte le funzioni con ALT (`ALT+G` gen, `ALT+1-9` memoria, `Q` poi `ALT+n` salva sopra, click della rotella = SPACE ambient). `ALT+P` (probe tecnico) funziona ancora ma non è nell'aiuto. La vecchia pagina ALT+V non c'è più. Altri tasti: `ENTER` risuona, `R` suono casuale, `I` init, `DEL` uscita audio, `ESC` esce.

| Gruppo | Parametri |
|---|---|
| SOUND | ENGINE (`SINE`, `TRI`, `SQUARE`, `SUPER`), TIMBRE, COLOR |
| SHAPE | ATTACK, DECAY, RELEASE (coda lenta), LENGTH, CUTOFF |
| HARMONY | PLAY (`NOTE` `CHORD` `PROG` `ARP` `ARP RND`), SCALE (`MINOR` `DORIAN` `PENTA` `LYDIAN`), PROG (`I-VI` `I-IV` `I-VII-VI` `II-V-I` `DICE`), VOICE (`TRIAD` 3, `7TH` 4, `9TH` 5 strette, `SOUL` 5 aperte: 1-5-7-9-3), STEP |
| FX | SPACE (riverbero + delay puntato 1/8 a 85 BPM, 5% di base), DRIVE, CRUSH, LFO RATE / DEPTH (movimento lento del filtro) |

BITS e LFO DEST non sono più nella lista (restano nei preset). 

- **Piccola orchestra**: ogni voce è stonata di pochi cent e parte qualche millisecondo dopo l'altra (strum di 0-23 ms), come mani sulla tastiera. Nelle progressioni ogni accordo finisce esattamente dove comincia il successivo, anche con RELEASE lungo: le voci non si accavallano.

- **85 BPM**: in PROG gli accordi durano mezzi battiti interi, il campione è già a tempo. Niente batteria.
- **Basso**: nessuno strumento di basso a parte. Gli accordi possono scendere sotto i 110 Hz (droni), solo le voci sotto i 60 Hz (zona kick) salgono di un'ottava. Nessun filtro aggiunto.
- **Audio**: WAV mono 16 bit a 16 kHz, tutto sintetizzato dalla CPU (nessun campione salvato). BITS scende fino a 8 bit per la grana.
- **CPU**: inviluppo ogni 8 campioni, niente divisioni per campione, note comuni tra accordi calcolate una volta; `test/CpuDemo` stima il render di ogni preset sull'8707 (2-7 s).

### Tempi di risposta

Ogni suono va calcolato prima di partire (circa 63 ms ogni 1000 campioni-voce sull'8707). Per questo:
- **Cache per tasto**: un tasto già suonato con gli stessi parametri riparte subito (`ready (no wait)`).
- **Precalcolo nei tempi morti**: dopo ogni tasto, mentre suona e mentre aspetti, il telefono calcola le 12 note vicine (prima le più vicine). Se premi un tasto mentre lavora, il precalcolo si ferma subito e il tuo tasto passa avanti. Massimo 1,5 MB di cache.
- Stima del primo tasto con il suono INIT: NOTE ~0,7 s, CHORD 3 voci ~2 s, CHORD 5 voci ~3,5 s, DICE ~4-8 s (`test/CpuDemo`). DICE non si precalcola perché ogni tasto è un tiro nuovo.

- **Limiti per CPU e RAM**: un evento (accordo o progressione) non può costare più di 20 voci-secondo; se LENGTH × voci × accordi supera il limite, LENGTH si accorcia da solo (la riga LENGTH mostra la durata vera). Caso peggiore ~25 s di calcolo, WAV più grande ~260 KB; la cache lascia sempre almeno 1 MB di memoria libera.

### Memoria (ALT+1..9)

Nove posti, salvati sul telefono (RecordStore MIDP, niente firma; `sign-test.bat` lo controlla con `P12_RecordStore`).
- `ALT+1..9` su un posto **vuoto** salva il suono attuale: tutti i parametri, la nota, il tiro di DICE e, se GEN è acceso, il seme della passeggiata.
- Su un posto **pieno** lo risuona. Poi i tasti nota **trasportano** quel tiro in un'altra tonalità invece di tirarne uno nuovo (anche GEN rifà la stessa passeggiata dalla nuova root). `Q` libera.
- `Q` e poi `ALT+n`: salva sopra un posto pieno.

### La nota root

Il tasto che premi è sempre la root (la tonica, grado I): `G` = tonalità di Sol nella scala scelta (es. Sol minore), `A` = La. `Z`/`X` cambiano solo l'ottava. In CHORD l'accordo è quello del grado I; in PROG e DICE il primo accordo è I e gli altri sono gradi della stessa scala (es. in La minore `I-VI` = Am → F). In GEN la passeggiata parte dalla root e resta entro un'ottava; la riga di stato mostra il grado di ogni passo (`GEN 5 F3 VI`), utile per studiare.

### La logica nascosta di GEN

Non compare sullo schermo. Ogni famiglia ha un compito:
- **Note: numeri primi.** La mossa successiva è un armonico naturale (3/2, 4/3, 5/4, 6/5, 8/5, 7/4, 11/8, 13/8), i rapporti più semplici escono più spesso (pesi anch'essi primi). Il risultato viene **agganciato alla nota più vicina della scala**, quindi è sempre in tonalità. In CHORD/PROG suona l'accordo diatonico di quel grado (in La minore: Am, C, Dm, Em, F, G), non lo stesso accordo spostato.
- **Tempo e forma: √2, √3** (Winchester) **e sezione aurea φ**, con lo stesso peso. Allungano o accorciano la durata (sempre mezzi battiti interi a 85 BPM) e muovono filtro e SPACE intorno ai valori che hai scelto, così il tappeto respira senza essere regolare.
- Accordatura: quasi sempre equabile, a volte naturale o sugli armonici primi (un colore leggero). Raramente (1 su 12) la tonalità si sposta di una quinta.

## Test desktop

```
./test/run-tests.sh
```

Compila `Synth.java`, scrive i WAV in `build/wav/`, fuzz di 3000 render, controllo intonazione per engine, MIDI/TONE passi GEN (più `gen_*.wav` da ascoltare) e stima dei tempi di render sull'8707.
Servono `javac` 8+ e `python3` con `numpy`.

## v1.1: novità

- 13 motori (ORGAN, WTAB, BELL, DRONE, ZAP in più), LFO, PLAY (NOTE/CHORD/ARP) con 8 scale
- 25 preset per categoria (drone, ambient, meditativi, arp, retro-futuro, installazioni): tasto **M** (Shift+M indietro)
- HOLD in loop senza click; **ALT+P** = probe sul telefono (RAM, MIDI, tempo di render)
- Lista parametri scorrevole (C/V)
- v1.1: parametro BITS (16/14/12/10/8 bit), i preset R* partono a 12 bit
- Render e avvio del Player su un thread separato: la tastiera non si blocca più durante i suoni lunghi; se premi più note durante un render vince l'ultima, `Q` annulla anche il render in corso
- Rotella: gestita con `trackwheelRoll`/`trackwheelClick` (le sole API presenti su BBOS 4.1) oltre a `navigationMovement`/`navigationClick` (4.2+)
