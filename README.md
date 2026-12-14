# BlocksTV v1.1.1

Puzzle a blocchi per **Android TV** con telecomando o gamepad. Puoi giocare offline e partecipare alla classifica mondiale senza creare un account. L’interfaccia è disponibile in italiano, inglese e greco.

[Scarica BlocksTV v1.1.1 per Android TV (APK firmato)](https://github.com/22pumba22/BlocksTV/releases/download/v1.1.1/BlocksTV_v1.1.1_release.apk)

## Classifica mondiale

Apri **Classifica** dalla Home per vedere i dieci migliori risultati. A fine partita, se rientri nella TOP 10, scegli un nome pubblico di massimo 10 caratteri con le frecce e il tasto OK. **Cancella** toglie l’ultimo carattere. **Pubblica** invia il risultato. **HOME** o **Indietro** chiede conferma prima di rinunciare.

Conta prima il punteggio, poi il numero di linee. A parità di entrambi resta davanti chi ha pubblicato prima. La data di pubblicazione è in UTC.

Se il servizio non è raggiungibile, la TV conserva il miglior risultato in sospeso. Al ritorno online l’app verifica se è ancora tra i primi dieci e chiede se vuoi pubblicarlo.

## Connessione e dati

L’app usa Internet per leggere la classifica e controlla la connessione per recuperare i risultati offline. Solo quando premi **Pubblica** invia al servizio Cloudflare il nome scelto, i punti, le linee, il livello e un identificativo casuale della partita. La classifica mostra nome, punti, linee e data. Scegli un soprannome che vuoi rendere pubblico.

[Codice del servizio](server/worker.js) · [Note per F-Droid](docs/FDROID.md)

![Home di BlocksTV](docs/screenshots/home_screen.png)

![BlocksTV gameplay](docs/screenshots/blockstv_gameplay.png)

## Controlli

| Input | Durante la partita |
|---|---|
| ← / → (telecomando, D-pad, stick sinistro) | Movimento |
| ↓ | Caduta veloce finché premuto |
| ↑ | Una rotazione per pressione / inclinazione |
| OK / Enter / pressione centrale del D-pad | Nessuna azione |
| A / B / X / Y del gamepad | Rotazione, come nella v0.8 |
| Play/Pause, Play, Pause oppure Start | Pausa / riprendi |
| L2 digitale o analogico | Pausa / riprendi |
| EXIT TCL (4095), Back, Select oppure R2 | Flusso di uscita |

Nei menu: D-pad e stick selezionano; OK / Enter oppure A / B / X / Y confermano.
La conferma resta disponibile nel popup di uscita e dopo GAME OVER, come prima.
Back / EXIT annullano la scelta del livello; durante la partita aprono o chiudono
il popup. ANNULLA riprende la partita, anche se era già in pausa, come nella v0.8.

### Controller economici / multi-modalità

- Frecce Android standard e modalità tastiera **W / A / S / D**: stessi comandi direzionali.
- Escape: Back / EXIT.
- Pulsanti Android generici `BUTTON_1` / `2` / `3` / `4`: A / B / X / Y.
- L2: assi `LTRIGGER` o `BRAKE`; R2: `RTRIGGER` o `GAS`.
- Il D-pad HAT ha precedenza sullo stick; una diagonale verso il basso privilegia la caduta.
- Stick: attivazione oltre 0,55 e rilascio sotto 0,35, rispettando anche la zona morta dichiarata dal dispositivo.
- Il telecomando conserva il repeat nativo; sul controller il movimento laterale ripete dopo 250 ms, poi ogni 100 ms.
- Nei menu e per la rotazione occorre tornare al centro prima di una nuova azione.

Le modalità proprietarie che inviano codici diversi da questi richiedono una
verifica sul controller. Il supporto implementato non equivale a certificazione
su ogni modello: usare la [checklist di collaudo](docs/COMPATIBILITY_CHECKLIST.md).

## Compilazione

- Android Studio e JDK 17 o compatibile
- Android SDK 35
- Android minimo API 23

Aprire la cartella del progetto in Android Studio, oppure:

```bash
./gradlew assembleDebug
```

Su Windows:

```bat
gradlew.bat assembleDebug
```

APK generato: `app/build/outputs/apk/debug/app-debug.apk`.
Versione `1.1.1`, version code `15`, compile / target SDK `35`.
L'APK debug è destinato al collaudo; una pubblicazione richiede la propria firma release.

## Modifiche e verifiche

Vedere [CHANGELOG](CHANGELOG.md), [rapporto di verifica](docs/VALIDATION.md)
e [note sugli asset](docs/ASSET_NOTES.md).

Gravità invariata per i livelli 1–10:
`600 / 515 / 445 / 380 / 330 / 285 / 245 / 210 / 180 / 155 ms`.

## Licenza

Il codice sorgente è distribuito con [licenza MIT](LICENSE).
