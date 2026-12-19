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

Barra in alto: al centro, in piccolo, ora (HH:MM) e batteria. La batteria usa `DeviceInfo.getBatteryLevel()`: `build.bat` prova prima `test/sign/P13_Battery.java` e la include solo se rapc non chiede la firma, altrimenti scrive `Battery: needs a signature` e resta solo l'ora. A destra resta l'area che risponde ai tasti (uscita, ottava, nota). Allo stesso modo `test/sign/P14_Backlight.java` prova `Backlight.enable`: se non serve la firma, lo schermo resta acceso mentre suona (play, ARM, loop: rinnovato ogni 3 s; in STOP vale il timeout del telefono), e build.bat scrive `Backlight: ok`; altrimenti vale il timeout del telefono.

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
| `Invio` | Preset successivo (poi i tuoi INT 1-9) |
| `ALT+I` / `ALT+O` | volume - / + (a passi di 10, tasti con - e +) |
| `R` | Repeat: rigioca l'ultima nota (`M` non fa nulla: è troppo vicino a B/N) |
| `Spazio` | schermo SYNTH ↔ SEQ; entrando in SEQ la sequenza parte da sola (continua anche su SYNTH, `Q` ferma) |
| `ALT+L` | Loop dello stesso suono, per campionare toni lunghi |
| `Q` | Stop |
| `ALT+1..9` | LOAD di INT n (menu secondario = carica) |
| `CAP+W E R S D F Z X C` | SAVE in INT 1..9 (sovrascrive; CAP anche premuto e rilasciato prima) |
| `I` | Reset parametri |
| `DEL` | Cambia uscita audio: WAV → MIDI → TONE |
| `ALT+P` | Probe: RAM, uscite audio, tempi di render |
| `Esc` | Esci |

Riga di stato: `render Xms  start Yms  ZKB`. **Questi due tempi sono il dato decisivo**: mandameli dopo la prima prova.

## Come si usa (v2.0: due schermi)

L'app ha **due schermi**, e `SPACE` (il tasto grande) passa dall'uno all'altro:

- **SYNTH**: il timbro. PRESET, SOUND e FX. Premi un tasto nota e senti il suono (in NOTE una nota sola, per ascoltare bene il timbro).
- **SEQ**: il sequencer generativo, l'unica funzione generativa (`ALT+G` non c'è più). Quando entri, la sequenza parte da sola dall'ultima nota (la root) e va avanti all'infinito: nota dopo nota, accordo dopo accordo o arpeggio dopo arpeggio secondo PLAY, finché non premi `Q`. Lo schermo fa da piccolo tutorial: in grande l'accordo o la nota che suona adesso con il grado (es. `D4  iv7`), sotto la tonalità, la scala e le sue note (es. `KEY A MINOR:  A B C D E F G`). Mentre la sequenza suona, **la root resta ferma**: la nota che premi diventa subito il prossimo accordo (o la prossima nota) della sequenza, costruito su quella nota dentro la scala, e poi la sequenza riprende da sola da lì. Per cambiare root: `Q` e poi il tasto della nuova root (su SEQ, a sequenza ferma, un tasto la fa ripartire da quella nota).

**Frasi**: ogni accordo dura 8-14 mezzi battiti (2,8-4,9 s a 85 BPM, 2,5-4,4 s a 95), mai lo stesso accordo due volte di fila, e un cambio di tonalità arriva solo dopo almeno 4 accordi nella stessa tonalità (in media ogni 28 accordi con 3 voci, 17 con 4, 10 con 5).

**VOICES decide quanto è complessa la sequenza**: con 3 voci triadi quasi sempre semplici (26% con un colore sus), mosse per quinte, quarte e terze e pochi cambi di tonalità; con 4 un misto (58% colorati); con 5 accordi ricchi (9, 6/9, soul, 61%), salti più ampi e insoliti (7/4, 11/8, 13/8), il doppio dei cambi di tonalità e i **rivolti**: metà degli accordi ha un'altra nota dell'accordo al basso (scritto `inv1` / `inv2`). Con 3 e 4 voci le voci si muovono già per la nota più vicina.

L'aiuto in basso cambia con lo schermo: su SEQ dice `A-L` prossimo accordo, `Q, key` nuova root, `SPACE` torna a SYNTH.

**Catena del suono**: SEQ decide solo note, accordi e durate. Ogni passo della sequenza è **una nota del synth**: l'oscillatore, poi l'inviluppo (ATTACK all'inizio del passo, sustain pieno, RELEASE alla fine del passo), poi gli effetti **in coda** su tutto il suono: CHORUS, poi SPACE (riverbero + delay), poi il livello. Prima di v2.0 in sequenza l'inviluppo non c'era (il passo era un loop tenuto), per questo ATTACK e RELEASE non si sentivano.

Torni su SYNTH con `SPACE` e **la sequenza continua**: puoi cambiare il suono mentre suona (ogni passo legge i parametri del momento). `Q` ferma sempre. La sequenza non cambia mai il timbro.

PLAY ha solo `NOTE`, `CHORD`, `ARP`: PROG non c'è più. In SEQ gli accordi sono sempre una progressione generata (modale, mai due uguali di fila, niente diminuiti, a volte un colore sus/add9/6). Un vecchio INT salvato in PROG si vede come CHORD.

`R` risuona l'ultimo suono, `ALT+L` lo ripete in loop per campionarlo. Ogni passo della sequenza suona come loop continuo finché il successivo non è pronto, quindi non ci sono silenzi anche se il calcolo è lento; i cambi cadono sui mezzi battiti a 85 BPM.

**Rotella**: gira = cambia il valore selezionato; click = SPACE a tre passi, 5% (aria) → 50% (ambient) → 95% (estremo), e risuona.

In basso c'è sempre l'aiuto: a sinistra i tasti principali (`C V` lista, `B N` valore, `Z X` ottava, `ENTER` preset, `SPACE` schermo SYNTH/SEQ, `Q` stop), a destra le funzioni a parte (`ALT+L` "loop to sample", loop infinito da campionare, `ALT+1-9` carica INT 1-9, `CAP+1-9` salva, `R` "play again", risuona una volta, `ALT+I O` volume). `ALT+P` (probe tecnico) funziona ancora ma non è nell'aiuto.

**Font di sistema**: il carattere del telefono si può cambiare (Opzioni > Schermo), quindi lo schermo non ha misure fisse: altezza delle righe, colonna delle barre, riga dei messaggi e aiuto si misurano dal font all'avvio. Con un font più grande si vedono meno righe della lista (almeno 3, scorrono con `C V`), le etichette dell'aiuto si tagliano alla loro colonna e, se lo spazio non basta, l'aiuto mostra solo le prime righe (le più usate: `SPACE Q` è sempre la prima). La vecchia pagina ALT+V non c'è più. Altri tasti: `R` risuona, `I` init, `DEL` uscita audio, `ESC` esce.

Lo schermo SYNTH ha il **timbro**, lo schermo SEQ il **motore** che compone dalla nota che premi.

| Gruppo | Parametri |
|---|---|
| SOUND | PRESET (solo timbro, + i tuoi INT 1-9), ENGINE (`SINE`, `TRI`, `SQUARE`, `SUPER`), TONE (0 puro, 100 ricco/nasale), CUTOFF, RESO (risonanza leggera del filtro, facoltativa: 0 di base e in tutti i preset, si sente con CUTOFF sotto 100, non fischia mai) |
| SHAPE | ATTACK (entrata: passi fini fino a 125 ms a metà corsa, poi fino a 2 s a 100), RELEASE (coda finale), LFO (una sola riga: quanto oscilla il filtro; la velocità la decide il preset, se non ne ha una è lenta, ~0,5 Hz). Il sustain è sempre pieno; LENGTH non è più a schermo: la durata delle note suonate a mano viene dal preset, in SEQ la decide la sequenza |
| FX | (in quest'ordine sullo schermo: SPACE, CHORUS, DRIVE, CRUSH) SPACE (riverbero da sala, combs 70-85 ms, + delay puntato 1/8 a 85 BPM; la manopola apre presto: 30 è già una stanza chiara, 100 è quasi tutto effetto), CHORUS (`OFF`, `CHORUS` anni 80 in mono: due copie ritardate 10 e 14 ms ±3 ms a 0,7 Hz in fase opposta; `VIBRATO`: 5,5 Hz), DRIVE (saturazione morbida, al massimo 2,2x), CRUSH |
| SEQ (schermo a parte, nomi in verde) | PLAY (`NOTE` `CHORD` `ARP`), SCALE (`MINOR` `DORIAN` `PENTA` `LYDIAN`), VOICES (3, 4, 5), BPM (85 di riferimento, fino a 95: tutto segue il tempo, passi, delay e arpeggio), MOVE (`OFF` `LIGHT` `MORE`: a ogni passo il filtro si muove da solo per √2, √3, φ intorno al tuo CUTOFF; LIGHT = un terzo del movimento. Spento di base; il tuo CUTOFF su SYNTH non cambia) |

**Due parti separate.** *SEQUENCER* (schermo SEQ): dalle note che suoni genera note, accordi, scale e tempo, e non tocca mai il suono. *TIMBRO* (PRESET, SOUND, FX): il suono, e non tocca mai PLAY, SCALE, VOICES né gli accordi.

**I preset sono solo timbro**: motore, tono, inviluppo, filtro, effetti (e il colore d'accordatura nascosto). 13 preset. I primi dieci sono la base *legacy*, rifatti sui suoni di Andrea: dalle registrazioni TAPE (seno pulito, wow di nastro lento, coda morbida), WARP (seno scuro a martelletto, vibrato da nastro storto a 4 Hz, 1,2 s), DRIFT (drone di seni con un compagno stonato che batte piano), HALO (pad di seno con vibrato profondo a 5,5 Hz); dai multicampioni SunVox/XM CASTLE (pad: seno + quarta sotto + quinta e ottava sopra), SHIMMER (seno + ottava), EPIANO (seno pulito che sfuma), FALLDANCE (pluck: seno + quinta sotto, vibrato 7 Hz), 7LEAD (lead: seno + quinta sotto, attacco lento), ALBINO (basso saw + sub). Dopo, solo tre aggiunte: FOG e CHOIR (pad) e BASIC, il suono di partenza (e di `I` init) perché è il più veloce da calcolare. Molti usano il motore nascosto STACK: seni puliti con un intervallo tenuto sotto o sopra la nota, come gli accordi a un dito dei tracker. Gli INT mostrano anche il preset a cui somigliano di più (es. `INT 3 DRIFT`). Ispirati a synth digitali e analogici fine anni '80 (phase distortion, workstation, additivi, poly analogici) e a pad su nastro anni '90. Alcuni usano motori "vintage" nascosti (FM, BELL, WTAB, ORGAN, PLUCK, SAW): la riga ENGINE ne mostra il nome, e con `B`/`N` scegli fra i motori semplici SINE, TRI, SQUARE, SUPER e STACK. Ogni render viene portato a un livello uniforme con un solo guadagno pulito (niente limitatore: piegava i seni puri e dava il fruscio da "bit crusher" su tutti i preset): picco circa -3 dB, al massimo 3x, e i suoni densi (organo, square) abbassati in media, così nessun suono salta fuori. Gli INT 1-9 invece sono istantanee complete: ricaricano anche armonia e modo.

BITS, LFO DEST, DECAY, COLOR (ora legato a TONE) e STEP non sono più nella lista (restano nei preset). `B`/`N` girano in tondo sulle liste (PRESET, PLAY, ENGINE, SCALE, VOICES): dopo l'ultimo valore torna il primo. Sulle barre 0-100 si fermano agli estremi, per non saltare da 100 a 0.

- **PROG generativa e modale**: parte sempre da I (il tasto premuto). Il basso degli accordi si muove ai dadi, con pesi primi: per quarte (13) e terze sotto (11) più spesso, quinte (7), gradi vicini (5), terze sopra (3). L'accordo tipico del modo esce di più (MINOR VI, DORIAN IV, LYDIAN II), niente accordi diminuiti, niente avanti-indietro, l'ultimo accordo non è I (il loop ci torna da solo). Ogni accordo dopo il primo prende un colore (sus2/sus4, add9, 6, 7sus4, 6/9) e una durata propria: la base allungata o accorciata per √2, φ, 1/√2, 1/φ, sempre in mezzi battiti a 85 BPM.
- **ARP**: suona le note dell'accordo (3, 4 o 5 secondo VOICES) su e giù, a sedicesimi di 85 BPM, nello stesso registro di CHORD. Ogni nota dell'accordo si calcola una volta sola: primo tasto ~1,5 s invece di ~4 s.

- **Piccola orchestra**: ogni voce è stonata di pochi cent e parte qualche millisecondo dopo l'altra (strum di 0-23 ms), come mani sulla tastiera. Nelle progressioni ogni accordo finisce esattamente dove comincia il successivo, anche con RELEASE lungo: le voci non si accavallano.

- **85 BPM**: in PROG gli accordi durano mezzi battiti interi, il campione è già a tempo. Niente batteria.
- **Basso**: nessuno strumento di basso a parte. Gli accordi possono scendere sotto i 110 Hz (droni), solo le voci sotto i 60 Hz (zona kick) salgono di un'ottava. Nessun filtro aggiunto.
- **Audio**: WAV mono 16 bit a 16 kHz, tutto sintetizzato dalla CPU (nessun campione salvato). BITS scende fino a 8 bit per la grana.
- **CPU**: inviluppo ogni 8 campioni, niente divisioni per campione, note comuni tra accordi calcolate una volta; `test/CpuDemo` stima il render di ogni preset sull'8707 (2-7 s).

### Tempi di risposta

Ogni suono va calcolato prima di partire (circa 63 ms ogni 1000 campioni-voce sull'8707). Per questo:
- **Cache per tasto**: un tasto già suonato con gli stessi parametri riparte subito (`ready (no wait)`).
- **Precalcolo nei tempi morti**: dopo ogni tasto, mentre suona e mentre aspetti, il telefono calcola le 12 note vicine (prima le più vicine). Se premi un tasto mentre lavora, il precalcolo si ferma subito e il tuo tasto passa avanti. Massimo 1,5 MB di cache.
- Stima del primo tasto con il suono INIT: NOTE ~0,7 s, CHORD 3 voci ~2 s, CHORD 5 voci ~3,5 s, PROG ~4-8 s (`test/CpuDemo`). PROG non si precalcola perché ogni tasto è un tiro nuovo.

- **Limiti per CPU e RAM**: un evento (accordo o progressione) non può costare più di 20 voci-secondo; se LENGTH × voci × accordi supera il limite, LENGTH si accorcia da solo (la riga LENGTH mostra la durata vera). Caso peggiore ~25 s di calcolo, WAV più grande ~260 KB; la cache lascia sempre almeno 1 MB di memoria libera.

### I tuoi suoni: INT 1-9 (internal memory)

Nove posti, salvati sul telefono (RecordStore MIDP, niente firma; `sign-test.bat` lo controlla con `P12_RecordStore`).
- **SAVE**: `CAP` + il tasto del numero (W E R S D F Z X C = 1..9) salva il suono attuale in INT n, sempre, sopra quello che c'era (la riga di stato scrive `SAVED INT n`). Salva tutti i parametri, la nota, il tiro di PROG e, se ARM è acceso, la passeggiata.
- Appena premi CAP compare a destra della riga di stato un tag `SAVE` vuoto (con ALT un tag `LOAD`), che aspetta il numero. Su SAVE e LOAD poi il tag si riempie per meno di un secondo: `SAVE` / `LOAD` a destra della riga di stato (al posto di SOUND / FX / COMPOSE).
- **LOAD**: `ALT+1..9` carica INT n e lo suona subito; poi i tasti nota lo suonano in altre tonalità.
- I posti pieni compaiono anche in fondo alla riga PRESET (`ENTER` o `B`/`N`). In PROG i tasti **trasportano** gli stessi accordi invece di tirarne di nuovi; `Q` libera.

### La nota root

Il tasto che premi è sempre la root (la tonica, grado I): `G` = tonalità di Sol nella scala scelta (es. Sol minore), `A` = La. `Z`/`X` cambiano solo l'ottava. In CHORD l'accordo è quello del grado I; in PROG il primo accordo è I e gli altri sono gradi della stessa scala (es. in La minore `i-VI` = Am → F). In GEN la passeggiata parte dalla root e resta entro un'ottava, e la tonalità degli accordi non si allontana più di un tritono (√2) dal tasto premuto, così non sale; la riga di stato mostra il grado di ogni passo (`GEN 5 F3 VI`), utile per studiare.

### La logica nascosta di GEN

Non compare sullo schermo. Ogni famiglia ha un compito:
- **Note: numeri primi.** La mossa successiva è un armonico naturale (3/2, 4/3, 5/4, 6/5, 8/5, 7/4, 11/8, 13/8), i rapporti più semplici escono più spesso (pesi anch'essi primi). Il risultato viene **agganciato alla nota più vicina della scala**, quindi è sempre in tonalità. In CHORD/PROG suona l'accordo diatonico di quel grado (in La minore: Am, C, Dm, Em, F, G), non lo stesso accordo spostato.
- **Tempo e forma: √2, √3** (Winchester) **e sezione aurea φ**, con lo stesso peso. Allungano o accorciano la durata (sempre mezzi battiti interi a 85 BPM), così il tappeto respira senza essere regolare.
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

### Il sequencer (schermo SEQ)

In SEQ ogni passo (accordo, nota o arpeggio) resta 2,8-4,9 s (8-14 mezzi battiti: 1, √2, √3, φ) ed è un unico clip lungo quanto il passo: dentro gira un loop di una battuta intera a 85 BPM (l'arpeggio: 2 battiti), senza giunture, e i bordi hanno 10 ms di dissolvenza, così il cambio di player non fa click. Per costare poco, ogni voce è calcolata una volta sola per 1, 2 o 4 battiti con un numero intero di cicli (intonazione entro ~3 centesimi) e poi ripetuta lungo la battuta. Il passo non è mai più corto del tempo che ha preso l'ultimo render, così il successivo è pronto prima (il player nuovo si prepara mentre il vecchio suona). La sequenza non cambia mai strumento: il suono resta quello che hai scelto tu (preset o INT); cambiano solo note, accordi e durate.

### Micro animazioni

Leggere, pensate per l'8707: una linea bianca (playhead) scorre sulla wave mentre il suono suona (in loop torna all'inizio), e in alto a destra un triangolo lime (play) che in ARM / ALT+L lampeggia a ogni mezzo battito a 85 BPM; a suono fermo diventa un quadratino grigio con STOP. Si aggiornano ogni sedicesimo (176 ms) e solo quando non c'è un calcolo in corso, così la CPU resta libera per il suono successivo. Più il tag SAVE / LOAD (CAP / ALT).
