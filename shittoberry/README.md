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
| Wheel (click), `Invio` | Rigioca l'ultima nota |
| `Spazio` | HOLD: suono in loop, per campionare toni lunghi |
| `Q` | Stop |
| `R` | Preset casuale |
| `I` | Reset parametri |
| `DEL` | Cambia uscita audio: WAV → MIDI → TONE |
| `ALT+P` | Probe: RAM, uscite audio, tempi di render |
| `ALT+V` (`?`) | Pagina d'aiuto con tutti i tasti (un tasto qualsiasi la chiude) |
| `Esc` | Esci |

Riga di stato: `render Xms  start Yms  ZKB`. **Questi due tempi sono il dato decisivo**: mandameli dopo la prima prova.

## Armonia (v1.2)

La lista parametri è in 4 gruppi, il nome del gruppo è in alto: **SOUND** (ENGINE TIMBRE COLOR), **SHAPE** (ATTACK DECAY LENGTH CUTOFF), **HARMONY** (PLAY SCALE PROG VOICE TUNE STEP), **FX** (DRIVE CRUSH BITS LFO). Spostandosi con C/V la riga di stato spiega il parametro.

| Parametro | Valori |
|---|---|
| PLAY | `NOTE`, `CHORD`, `PROG` (progressione), `ARP` (su e giù), `ARP RND` |
| SCALE | `MINOR`, `DORIAN`, `MAJOR`, `LYDIAN`, `PENTA` (pentatonica minore) |
| PROG | `I-VI`, `I-IV`, `I-VII-VI` (cinematica), `II-V-I` (soul/jazz), `I-V-VI-IV` (pop), `VI-VII-I` (epica). Gradi della scala: il tasto premuto è la tonalità |
| VOICE | `TRIAD`, `7TH`, `9TH` (1-3-7-9). Le note restano vicine tra un accordo e l'altro |
| TUNE | `EQUAL` (temperamento equabile), `JUST` (rapporti puri 5-limit), `PRIME` (serie armonica: 7/4, 11/8, 13/8, 17/16), `ROOTS` (accordo 1 : √2 : √3 : 2) |

Ogni accordo di PROG dura LENGTH. Il render costa circa 63 ms ogni 1000 campioni-voce sull'8707: una progressione di 3 accordi a 4 voci da 0,8 s chiede ~10 s. La riga di stato mostra la stima (`render ~10s...`); **ripremendo la stessa nota con gli stessi parametri il suono riparte subito** (`replay (no render)`), e con HOLD gira in loop.

Preset nuovi: `P SOUL 7TH`, `P CINEMA`, `P HIPHOP`, `P WESTMINSTER` (√2, √3), `P PRIME BELLS`.

## Engine

`SINE` (wavefold) · `PULSE` (PWM) · `SAW` (+sub) · `TRI` (wavefold) · `NOISE` (sample&hold a pitch) · `FM` (2 operatori) · `SUPER` (3 saw detune) · `PLUCK` (Karplus-Strong)

Parametri: TIMBRE, COLOR, LENGTH (0.1-4.1 s), ATTACK, DECAY, CUTOFF (LP 2 poli che si chiude con l'inviluppo), CRUSH (bit + rate), DRIVE.

## Test desktop

```
./test/run-tests.sh
```

Compila `Synth.java`, scrive i WAV in `build/wav/`, fuzz di 3000 render, controllo intonazione per engine.
Servono `javac` 8+ e `python3` con `numpy`.

## v1.1: novità

- 13 motori (ORGAN, WTAB, BELL, DRONE, ZAP in più), LFO, PLAY (NOTE/CHORD/ARP) con 8 scale
- 25 preset per categoria (drone, ambient, meditativi, arp, retro-futuro, installazioni): tasto **M** (Shift+M indietro)
- HOLD in loop senza click; **ALT+P** = probe sul telefono (RAM, MIDI, tempo di render)
- Lista parametri scorrevole (C/V)
- v1.1: parametro BITS (16/14/12/10/8 bit), i preset R* partono a 12 bit
- Render e avvio del Player su un thread separato: la tastiera non si blocca più durante i suoni lunghi; se premi più note durante un render vince l'ultima, `Q` annulla anche il render in corso
- Rotella: gestita con `trackwheelRoll`/`trackwheelClick` (le sole API presenti su BBOS 4.1) oltre a `navigationMovement`/`navigationClick` (4.2+)
