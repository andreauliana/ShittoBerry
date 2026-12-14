# ShittoBerry v1

Generatore di suoni lo-fi per BlackBerry 8707 (serie 8700, BBOS 4.1). App Java, non un OS: il sistema è firmato e non si sostituisce.

## Concetti chiave

| Tema | Scelta |
|---|---|
| Hardware | PXA901 312 MHz, 16 MB RAM, 320x240, niente slot scheda, uscita solo dal jack 2,5 mm (serve adattatore 3,5) |
| Piattaforma | Java CLDC 1.1 / MIDP 2.0, API BlackBerry per la UI, MMAPI per l'audio |
| Architettura | render poi play: il DSP calcola un WAV intero in memoria, un solo Player lo riproduce |
| DSP | solo interi (niente float), tabella sinusoidale unica, 16 bit mono 16000 Hz |
| Lo-fi | conseguenza naturale delle risorse; CRUSH e BITS lo rendono voluto |
| Controllo | tastiera QWERTY (la rotella è solo opzionale perché salta) |
| Uso | suoni da campionare dal jack, drone, ambient, installazioni |

## Controlli

| Tasti | Funzione |
|---|---|
| A S D F G H J K L / W E T Y U O P | note (bianchi / neri) |
| Z / X | ottava giù / su |
| C / V | parametro prec. / succ. |
| B / N | valore giù / su |
| M (Shift+M) | preset successivo (precedente) |
| R / I | casuale / init |
| Spazio | HOLD in loop |
| Q | stop |
| P | probe: RAM, MIDI, tempi di render |
| Invio, Esc | riproduci, esci |

## Installazione su XP (ordine)

1. XP SP3
2. JDK 5u22 a 32 bit
3. BlackBerry JDE 4.2.1 (fallback 4.1.0)
4. BlackBerry Desktop Software 4.x
5. `build.bat`, poi `load.bat` (JavaLoader via USB)

Link e note: `docs/RICERCA-FATTIBILITA.md`.

## Da verificare sul telefono

- Il WAV a 16000 Hz viene accettato (altrimenti `AUDIO ERR`: prova `RATE = 8000`)
- Tempi di render (barra di stato e tasto P)
- L'app parte senza firma RIM
- La risoluzione reale dell'uscita audio non è documentata
