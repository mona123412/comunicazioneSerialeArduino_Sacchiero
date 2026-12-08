package com.mycompany.comunicazioneserialearduino_sacchiero;

import com.fazecast.jSerialComm.SerialPort;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

// apre la porta seriale, invia un byte, riceve una riga di testo, chiude la porta
public class GestioneComunicazione {

    private final SerialPort sp;
    private final BufferedReader lettore;

    // unico oggetto di comunicazione dell'app: viene creato in App.start() e usato dal controller
    public static GestioneComunicazione istanza = null;

    public GestioneComunicazione(String com, int baudRate) throws IOException {
        sp = SerialPort.getCommPort(com);
        // baud rate, 8 bit di dati, 1 bit di stop, nessun bit di parita' (il formato predefinito di Arduino)
        sp.setComPortParameters(baudRate, 8, 1, SerialPort.NO_PARITY);

        // TIMEOUT_READ_SEMI_BLOCKING: la lettura aspetta finche' arriva almeno un byte e poi restituisce quelli disponibili
        // con quella completamente bloccante invece aspetterebbe di riempire tutto il buffer del BufferedReader (8192 byte)
        // TIMEOUT_WRITE_BLOCKING: la scrittura aspetta che il byte sia inviato
        // 0 = in lettura aspetta senza limite di tempo, 1000 = in scrittura aspetta al massimo 1 secondo
        // le due costanti si uniscono con | perche' sono bit diversi dello stesso parametro
        sp.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING | SerialPort.TIMEOUT_WRITE_BLOCKING, 0, 1000);

        if (!sp.openPort()) {
            throw new IOException("Impossibile aprire la porta " + com);
        }

        // getInputStream() da' i byte grezzi della porta, InputStreamReader li trasforma in caratteri
        // BufferedReader aggiunge readLine(), che raccoglie i caratteri fino a "\r\n" (lo manda Serial.println)
        lettore = new BufferedReader(new InputStreamReader(sp.getInputStream()));
    }

    // scrive un byte sulla porta, flush() lo fa partire subito invece di tenerlo in attesa nel buffer
    public void invia(byte messaggio) throws IOException {
        sp.getOutputStream().write(messaggio);
        sp.getOutputStream().flush();
    }

    // aspetta una riga intera da Arduino e la restituisce senza "\r\n", es. "512"
    // si blocca finche' la riga non arriva, quindi va chiamata da un thread separato (vedi avviaRicezione nel controller)
    // restituisce null se la porta e' stata chiusa
    public String riceviRiga() throws IOException {
        return lettore.readLine();
    }

    public void chiudi() {
        if (sp.isOpen()) {
            sp.closePort();
        }
    }
}
