# Richiesta di autorizzazione a pubblicare un messaggio sul forum

Buongiorno,

sono lo sviluppatore di *FamilyLegacy*, un'applicazione genealogica che sto utilizzando e migliorando progressivamente, e vorrei chiedervi se sia possibile pubblicare nel forum un messaggio per cercare beta tester.

Prima di scrivere nulla, preferisco avere la vostra approvazione: non vorrei violare il regolamento del forum né creare disagio alla community.

## Di cosa si tratta

FamilyLegacy è un software open source (licenza MIT) il cui obiettivo non è soltanto costruire alberi genealogici, ma aiutare a documentare l'intero processo di ricerca genealogica: fonti e citazioni, ipotesi, conflitti tra evidenze, attività di ricerca, conclusioni motivate, luoghi storici e calendari storici.

Non nasce per sostituire gli strumenti esistenti (GEDCOM, Gramps, ecc.), ma per affrontare aspetti che spesso vengono gestiti esternamente con note e fogli Excel. Importa da GEDCOM e Gramps, produce report in vari formati (Word, PDF, EPUB, HTML, sito statico) e gestisce la privacy delle persone viventi. E' sotto la licenza MIT; esiste un installer per Windows.

Documentazione: https://github.com/mtrevisan/FamilyLegacy/wiki

## Cosa vorrei pubblicare

Il testo del messaggio che vorrei pubblicare è riportato in fondo a questa richiesta. Lo scopo è raccogliere feedback sinceri da genealogisti che facciano ricerca concreta su documenti e fonti: cosa funziona, cosa è poco intuitivo, cosa manca.

Non ho alcun fine commerciale e non intendo fare pubblicità invasiva: si tratterebbe di un unico messaggio, e sarei disponibile a rispondere a domande e a seguire la discussione.

## Domande

- E' consentito pubblicare un messaggio di questo tipo nel forum?
- In quale sezione sarebbe più opportuno inserirlo?
- Ci sono regole particolari (formato, lunghezza, link esterni, autopromozione) che devo rispettare?
- Preferite che modifichi o accorci il testo in qualche modo?

Se il messaggio non fosse adatto al forum, vi ringrazio comunque per l'attenzione e accetterò volentieri eventuali suggerimenti su dove proporlo.

Grazie per il tempo dedicato e per il lavoro che svolgete per la community.

Cordiali saluti

---

## Testo del messaggio proposto

# FamilyLegacy - Ricerca di beta tester

Ciao a tutti,

negli ultimi anni ho sviluppato *FamilyLegacy*, un'applicazione genealogica che sto utilizzando e migliorando progressivamente.

L'obiettivo non è soltanto costruire alberi genealogici, ma aiutare a documentare l'*intero processo di ricerca genealogica*:

- persone, eventi, luoghi e relazioni
- fonti e citazioni
- ipotesi e possibili identità duplicate
- attività di ricerca e domande aperte
- conclusioni motivate e gestione delle evidenze in conflitto
- contesto storico e culturale
- luoghi storici e cambi di giurisdizione nel tempo
- calendari storici e date complesse

L'enfasi non è sul memorizzare più dati, ma sull'aiutare i genealogisti a ragionare sui dati.

## Cosa cerca di fare FamilyLegacy

FamilyLegacy non nasce per sostituire gli strumenti esistenti, ma per affrontare alcuni aspetti della ricerca genealogica che spesso vengono gestiti in modo esterno tramite note, fogli Excel o documenti separati.

### Rispetto a GEDCOM

GEDCOM è eccellente come formato di scambio e per rappresentare l'albero genealogico risultante.

FamilyLegacy cerca di aggiungere una rappresentazione strutturata di:

- evidenze e citazioni
- conflitti tra fonti
- ipotesi genealogiche
- conclusioni documentate
- attività di ricerca
- task e ricerche future
- contesto storico e culturale

In altre parole, GEDCOM rappresenta molto bene il risultato della ricerca; FamilyLegacy cerca di rappresentare anche il percorso che ha portato a quel risultato.

### Rispetto a Gramps

Gramps è probabilmente uno dei software genealogici più completi oggi disponibili e molte idee di FamilyLegacy nascono proprio da esigenze emerse utilizzandolo.

FamilyLegacy pone però un'enfasi particolare su:

- gestione esplicita delle conclusioni
- tracciamento delle ipotesi
- documentazione dei conflitti
- workflow di ricerca
- modellazione dei luoghi storici e delle giurisdizioni mutevoli
- supporto ai calendari storici

L'obiettivo non è avere semplicemente più funzioni, ma rendere esplicito il ragionamento genealogico.

### Rispetto a Excel e note personali

Molti genealogisti utilizzano fogli Excel, documenti Word, taccuini o file di testo per conservare:

- ricerche effettuate
- fonti già consultate
- ricerche negative
- ipotesi
- conflitti
- cose da verificare

FamilyLegacy cerca di integrare queste informazioni direttamente nel modello genealogico, mantenendo insieme:

- dati
- fonti
- ricerca
- conclusioni

In questo modo la documentazione del lavoro genealogico rimane collegata alle persone, ai luoghi, e agli eventi a cui si riferisce.

## Alcune caratteristiche

- gestione avanzata di luoghi storici e cambi di giurisdizione
- supporto a calendari storici
- gestione delle fonti con estratti e riferimenti ai documenti
- foto con le persone indicate: il ritaglio di un volto (o di un gruppo) in un'immagine è collegato alla persona, senza copie del file; il visualizzatore disegna i riquadri, mostra i nomi al passaggio del mouse e con un clic apre la scheda della persona
- "Perché lo crediamo?": per un fatto (una data di nascita, un attributo, una relazione) la catena completa asserzione, citazione, estratto, fonte, con le citazioni a favore e quelle contrarie, la confidenza, le asserzioni concorrenti, le conclusioni collegate e il percorso del ragionamento
- mappa della completezza degli antenati: per una persona, generazione per generazione, quanti antenati sono noti e quanto sono documentati (ben provato, citato, senza citazione, in conflitto, mancante), con l'elenco di cosa cercare per primo; chi è antenato in più modi (pedigree collapse) è evidenziato
- storia di un luogo: scelto un luogo, chi ci è stato, cosa è successo in ordine di data e quali giurisdizioni lo contenevano in ciascuna epoca (la gerarchia dei luoghi cambia nel tempo), con la scelta di contare anche i luoghi che ne fanno parte
- libro delle storie: le storie scritte nelle schede (note di tipo "storia") in un solo documento, un capitolo ciascuna, nell'ordine degli eventi di cui parlano e con l'elenco dei fatti su cui si basano; per chi non ha una storia propria, ne scrive una sul momento dai fatti del file (individui, gruppi e luoghi), senza salvarla; si può limitare a un solo record. Il comando "Bozza di storia" della persona fa la stessa cosa e la lascia modificare, con ogni frase collegata all'evento da cui nasce
- flusso di lavoro secondo il Genealogical Proof Standard: domanda di ricerca, raccolta delle prove, analisi dei conflitti, conclusione e dichiarazione di prova (generata dal file); per ogni domanda dice cosa manca ancora perché la conclusione si possa considerare ragionevolmente provata
- tracciamento delle attività di ricerca
- supporto alla documentazione del ragionamento genealogico
- strumenti di assistenza alla ricerca
- tag liberi (es. "Brick Wall", "Da verificare") da attaccare a persone, luoghi, fonti e ricerche: si cercano, si filtrano e hanno un report; restano nell'applicazione e non nel file
- workflow esplicito per ipotesi, conflitti e conclusioni
- gestione della privacy (persone viventi, livelli di riservatezza) per viste, report ed esportazione
- interfaccia a tre livelli (Basic, Standard, Advanced) con suggerimenti contestuali: si usa come un normale programma genealogico e le funzioni di ricerca emergono quando servono

## Semplice o completo, a scelta

Non è necessario usare tutto: l'interfaccia ha tre livelli, che si cambiano da *Settings > Interface Level*.

- **Basic** (predefinito): un programma genealogico tradizionale (persone, famiglie, eventi, luoghi, fonti, media); i concetti di ricerca non compaiono.
- **Standard**: aggiunge il flusso di ricerca (domande, attività, task, ipotesi di identità).
- **Advanced**: tutto, comprese conclusioni, norme culturali, eventi storici e impatti di contesto.

Il file è lo stesso a tutti i livelli: cambia solo ciò che l'interfaccia mostra, e nulla viene perso passando da un livello all'altro.

I concetti più avanzati vengono inoltre *suggeriti quando servono*, con una riga discreta in fondo all'editor del record, mai con finestre che interrompono il lavoro. Per esempio: fonti che si contraddicono, un possibile duplicato, una data stimata per consuetudine senza la norma che la giustifica, un luogo che ha cambiato giurisdizione o nome nel tempo. Le parole si adattano al livello (a Basic: "Possible duplicate person detected"; a Standard e Advanced: "Create Identity Hypothesis..."). I suggerimenti si possono nascondere, ignorare o disattivare del tutto da *Settings > Suggestions in the Editors*.

## Importazione e report

- **Importazione** da GEDCOM (5.5, 5.5.1 e 7) e da Gramps (XML), così è possibile provarlo con i propri dati senza ricominciare da zero. L'originale non viene mai modificato e, al termine, un report elenca ciò che non è stato possibile convertire.
- **25 tipi di report** (antenati, discendenti, libro di famiglia, bibliografia, ricerche ancora da verificare, conflitti tra evidenze, ...) in testo, Markdown, HTML, Word, PDF, EPUB e sito web statico.
- I dati sono salvati in un formato proprio, testuale e aperto: *FLEF* (Family LEgacy Format).

## Requisiti e licenza

**Requisiti di sistema**

- Windows 10 o 11, 64 bit.
- Memoria: 4 GB come minimo (file fino ad alcune migliaia di persone); 8 GB consigliati per un file di 50.000 persone (circa 7 KB di memoria per persona, circa il doppio con la cronologia delle modifiche); 16 GB per il libro di famiglia di un file così grande.
- Disco: circa 150 MB per il programma, più lo spazio libero di una copia del file (il salvataggio scrive prima un file temporaneo accanto all'originale). Font e componenti opzionali si scaricano a richiesta.
- Schermo: almeno 1280 x 720 (la finestra non scende sotto 900 x 500); consigliato 1920 x 1080.
- Internet non è necessario: serve solo per il controllo degli aggiornamenti, i download opzionali, le mappe, la geocodifica e le ricerche esterne.

**Licenza e lingua**

- Software open source, licenza MIT.
- Esiste un installer per Windows, con controllo degli aggiornamenti integrato.
- **L'interfaccia e la guida in linea sono attualmente solo in inglese.**

## Documentazione

https://github.com/mtrevisan/FamilyLegacy/wiki

## Cosa significa essere beta tester

Il programma è in sviluppo attivo e non è ancora una versione definitiva. Partecipare vuol dire accettarne le conseguenze:

- **arriveranno nuove versioni, anche spesso**, con correzioni di errori (bugfix) e novità: l'installer ha il controllo degli aggiornamenti integrato e conviene installarle man mano, perché il problema che avete segnalato sarà quasi sempre risolto lì;
- **potreste incontrare errori**, comportamenti poco chiari o funzioni incomplete; segnalarli, con i passi per riprodurli, è proprio il contributo che chiedo;
- **i vostri dati sono importanti**: lavorate su una copia del vostro file (l'importazione non modifica mai l'originale) e fate copie di sicurezza regolari, come per qualsiasi software in fase di prova;
- le segnalazioni e i suggerimenti vengono letti e tenuti in conto, ma non posso promettere tempi o che ogni richiesta venga accolta.

## Cerco feedback

Sto cercando genealogisti interessati a provarlo e a fornire feedback sinceri:

- cosa funziona bene
- cosa è poco intuitivo
- cosa manca
- cosa potrebbe essere migliorato
- quali problemi reali della ricerca genealogica non sono ancora coperti

Non è necessario essere esperti di informatica: mi interessa soprattutto il punto di vista di chi fa ricerca genealogica concreta su documenti e fonti.

Se qualcuno fosse interessato a provarlo, sarò felice di fornire maggiori informazioni e raccogliere suggerimenti.

Grazie!
