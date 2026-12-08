/*
 * Arduino -> PC: ogni 100 ms scrive sulla seriale il valore letto da A0 (0..1023) come testo, una riga per valore (es. "512\r\n")
 * PC -> Arduino: riceve un byte e usa i suoi primi 3 bit per accendere/spegnere i LED
 *   bit 0 -> pin 2 (rosso), bit 1 -> pin 3 (verde), bit 2 -> pin 4 (blu)
 *   es. 1 = 001 solo pin 2, 6 = 110 pin 3 e 4, 0 = tutti spenti
 * qui non si decide quale LED accendere, lo decide l'app JavaFX
 */

const int PIN_TRIMMER = A0;
const int PIN_LED[] = {2, 3, 4};          // l'indice del pin nell'array (0, 1, 2) e' anche il numero del bit che lo comanda
const unsigned long PERIODO_INVIO = 100;  // millisecondi tra un invio e l'altro

// momento (in ms dall'accensione) dell'ultimo invio, unsigned long perche' e' il tipo restituito da millis()
unsigned long ultimoInvio = 0;

void setup() {
  // apre la seriale a 9600 baud, la stessa velocita' di BAUD_RATE in App.java
  Serial.begin(9600);

  // imposta i 3 pin dei LED come uscite e li spegne
  for (int i = 0; i < 3; i++) {
    pinMode(PIN_LED[i], OUTPUT);
    digitalWrite(PIN_LED[i], LOW);
  }
}

void loop() {
  // se nel buffer di ricezione c'e' almeno un byte arrivato dal PC lo legge
  if (Serial.available() > 0) {
    byte comando = Serial.read();

    // per ogni LED estrae il suo bit dal comando:
    // comando >> i sposta a destra di i posizioni portando il bit i in fondo, & 1 tiene solo quel bit (0 o 1)
    // 0 e 1 valgono come LOW e HIGH quindi si possono passare direttamente a digitalWrite
    for (int i = 0; i < 3; i++) {
      digitalWrite(PIN_LED[i], (comando >> i) & 1);
    }
  }

  // millis() restituisce i ms passati dall'accensione: se ne sono passati almeno PERIODO_INVIO dall'ultimo invio invia
  // non si usa delay(100) perche' blocca tutto il loop e per 100 ms i comandi arrivati non verrebbero letti
  if (millis() - ultimoInvio >= PERIODO_INVIO) {
    ultimoInvio = millis();

    // println scrive il numero come testo seguito da "\r\n", che lato Java fa terminare la readLine()
    Serial.println(analogRead(PIN_TRIMMER));
  }
}
