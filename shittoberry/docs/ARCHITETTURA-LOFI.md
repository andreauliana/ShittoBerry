# Step 3 e 4: architettura e possibilità lo-fi

## Architettura

```
QWERTY / wheel ──> SynthScreen (stato + UI + scope)
                        │ note MIDI + int[9] parametri
                        v
                   Synth.render()   (DSP a soli interi, nessun net.rim)
                        │ byte[] WAV completo (16 bit, mono, 16000 Hz)
                        v
                   AudioOut (MMAPI Player, 1 voce) ──> jack 2.5 mm ──> sampler / DAW
```

Principio: **render, poi riproduzione**. La CPU non regge sintesi in streaming con filtri, quindi ogni nota viene calcolata per intero in memoria e poi suonata come campione.

| Modulo | Responsabilità | Vincoli |
|---|---|---|
| `Synth` | Oscillatori, inviluppo, filtro, drive, crush | Solo `int`/`long`, niente allocazioni nel loop, nessuna API del telefono (testabile su desktop) |
| `SynthScreen` | Tastiera, parametri, scope | Disegno a mano su 320x240, font 11 px |
| `AudioOut` | Un Player alla volta, loop per HOLD | Chiude il Player precedente a ogni nota |

Catena di segnale per campione:
`oscillatore → inviluppo (attacco lineare, decay cubico/piatto) → LP 2 poli (si chiude con l'inviluppo) → drive (soft clip cubico) → crush (bit + hold) → WAV`

Scelte di costo:

| Scelta | Perché |
|---|---|
| Tabella seno 256 punti con interpolazione | Niente `Math.sin` a runtime (float software lento) |
| Fase a 32 bit senza segno | Frequenza precisa, wrap gratuito |
| Aritmetica Q15 | Moltiplicazioni intere, niente divisioni nel percorso caldo (solo qualche `/100`) |
| Inviluppo con accumulatore Q23 | Una sola divisione per render |
| Rumore xorshift32 | Deterministico: stessa nota, stesso suono |

## Engine

| Engine | TIMBRE | COLOR |
|---|---|---|
| SINE | wavefold 1x-4x | - |
| PULSE | larghezza impulso 50% → ~8% | - |
| SAW | sub-oscillatore -1 ottava | - |
| TRI | wavefold | - |
| NOISE | 0 = bianco, alto = sample&hold al pitch | - |
| FM | indice di modulazione (segue l'inviluppo) | rapporto 1-8 |
| SUPER | mix delle 2 saw detune | detune fino a ~50 cent |
| PLUCK | luminosità dell'eccitazione | sustain della corda |

## Step 4: possibilità al limite dell'architettura

### Budget

| Risorsa | Limite | Uso v1 |
|---|---|---|
| RAM | 16 MB totali, condivisi con OS | 15-90 KB per suono |
| CPU | 312 MHz, JVM | da misurare (`render`) |
| Voci | 1 Player MMAPI | 1 (la polifonia si ottiene mixando nel render) |
| Banda audio | Nyquist 8 kHz a 16000 Hz | Armoniche sopra 8 kHz diventano alias: **è il carattere lo-fi** |
| Uscita | Mono, jack 2.5 mm | - |

### Cosa si può aggiungere (ordine per costo/beneficio)

| Idea | Costo CPU | Valore |
|---|---|---|
| **Cache di Player** per le note già renderizzate | Nessuno | Toglie la latenza di avvio, la cosa più importante per suonarlo |
| **Batteria**: kick (seno con sweep), snare (rumore + tri), hat (rumore filtrato) | Basso | Perfetta per campionare |
| **Ring mod** e morph wavetable | Basso | Timbri metallici/vocali |
| **Delay** (anello da 250 ms = ~2800 campioni) | Basso | Spazio, già pronto per il lo-fi |
| **Pitch per ricampionamento** (interpolazione intera) | Basso | Chop/vinile, riuso di un campione in tutte le note |
| **Sequencer a 8-16 step** renderizzato in un solo buffer (max 4 s) | Medio | Loop pronti da campionare |
| **Accordi** (3 voci sommate nel render) | x3 | Pad e stab |
| **Riverbero** Schroeder (4 comb + 2 allpass) | Medio | Coda lunga, ma costoso |
| Preset su `PersistentStore` | Nessuno | Salvare i suoni |

### Rate di campionamento

| Rate | CPU | RAM | Note |
|---|---|---|---|
| 8000 Hz | -27% | -27% | Più sporco, Nyquist 4 kHz |
| **16000 Hz** (v1.1; v1 era 11025) | base | base | Buon compromesso |
| 22050 Hz | x2 | x2 | Più pulito, probabilmente al limite |

### Limiti da accettare

- Niente sintesi in tempo reale: la modulazione dei parametri vale solo alla nota successiva.
- Latenza di avvio del Player (da misurare).
- Niente export su scheda: l'unica uscita dei suoni è il jack verso un registratore o un campionatore.
- PLUCK: ritardo intero, a note alte l'intonazione si sposta (fino a ~80 cent sopra C6).
- Saw e pulse non sono band-limited: l'alias fa parte del suono.

### Flusso di campionamento consigliato

1. Volume del telefono al massimo (l'app imposta già `VolumeControl` a 100).
2. Jack 2.5 mm → adattatore → ingresso line del campionatore o dell'interfaccia.
3. Toni lunghi: `Spazio` (HOLD) e registra.
4. Tagli e normalizzazione nel campionatore o nel DAW.

## Roadmap

| Versione | Contenuto |
|---|---|
| v1 (questa) | Tastiera, 8 engine, scope, misura di render e start |
| v1.1 | Correzioni dopo la prima prova su device (formato, rate, latenza) |
| v2 | Cache di Player, batteria, delay, preset |
| v3 | Sequencer a step e accordi |

## v1.1: palette timbrica e asset del sistema

### Motori (13)
| Motore | Costo | Uso |
|---|---|---|
| SINE, PULSE, SAW, TRI, NOISE, FM, SUPER, PLUCK | basso | come v1 |
| ORGAN | 5 sinusoidi (draw-bar) | pad, organo, meditativo |
| WTAB | tabelle da 256 punti generate all'avvio dalla sinusoide, morph tra 8 forme (sine, hollow, saw, square, "ah", "oo", bell, glass) | ambient, voci, drone |
| BELL | FM con rapporti inarmonici (1, 1.41, 2, 2.76, 3.5, 4.07, 5.4, 7) e indice che decade | campane, ciotole, vetro |
| DRONE | 4 parziali (radice, radice detunata, quinta, sub ottava) con wavefold lento | tanpura, om, installazioni |
| ZAP | impulso con sweep di pitch (su/giù) | laser, effetti retro-futuro |

### LFO (rate 0,05-12,5 Hz, triangolare) e destinazioni
OFF, PITCH (vibrato), CUTOFF, AMP (tremolo), TIMBRE.

### Modalità PLAY
NOTE, CHORD (tonica + terza + quinta nella scala scelta), ARP UP/DOWN/UPDN/RND su 8 passi, con 8 scale (MAJOR, MINOR, PENTA, MIN PENT, DORIAN, LYDIAN, WHOLE, HIRAJOSHI). Le code delle note si sommano nello stesso buffer.

### Loop senza click (HOLD)
Si renderizza 25% di campioni in più, inviluppo costante, e la coda viene sfumata (crossfade) nella testa. Il test desktop verifica il salto tra ultimo e primo campione. Per gli arpeggi la coda dell'ultima nota rientra nell'inizio del buffer.

### 25 preset per categoria (tasto M, Shift+M indietro)
DRONE (tanpura, om, sub tide), AMBIENT (glass, slow air, fog pad), MEDITATIVE (bowl, chime, breath, lotus), ARP (plucks, neon saw, glass arp, random), RETRO-FUTURO (laser, chip lead, VHS pad, cassette, FM bass), INSTALLAZIONI (hum, static, sonar, choir, tape organ).

### Riuso di asset e risorse del sistema (ricerca)
- Nessuna evidenza che un'app possa leggere come file le suonerie in ROM. Nessuna scorciatoia sicura.
- Il sistema offre riproduzione MIDI/toni (`Manager.playTone`, `Alert.startAudio`, player MIDI se il modello è "polifonico": per l'8707 non confermato). Il tasto **P** (probe) lo verifica sul telefono: RAM libera, presenza di content type MIDI, tempo di render di ogni motore.
- Riuso interno: una sola tabella sinusoidale per tutti i motori, tabelle WTAB derivate da essa, un solo Player MMAPI, aritmetica intera.
- Il costo di CPU è mostrato nella barra di stato (`w` = migliaia di campioni sintetizzati): CHORD costa 3 voci, ARP 8 note.
