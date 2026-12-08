package com.mycompany.comunicazioneserialearduino_sacchiero;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.io.IOException;

public class PrincipaleController {

    // valore del bit di ogni LED nel byte inviato ad Arduino, stesso ordine di PIN_LED nello sketch
    private static final int LED_ROSSO = 1; // 001, bit 0 -> pin 2
    private static final int LED_VERDE = 2; // 010, bit 1 -> pin 3
    private static final int LED_BLU   = 4; // 100, bit 2 -> pin 4

    // soglie che dividono 0..1023 in tre parti circa uguali (1024 / 3 = 341)
    private static final int SOGLIA_BASSA = 341;
    private static final int SOGLIA_ALTA  = 682;

    // punti visibili nel grafico: Arduino ne manda 10 al secondo quindi sono gli ultimi 10 secondi
    private static final int MAX_PUNTI = 100;

    // colore di riempimento dei cerchi quando il LED e' spento
    private static final Color SPENTO = Color.web("#3a3a3a");

    // @FXML: FXMLLoader assegna a questi campi gli oggetti del file principale.fxml che hanno lo stesso fx:id
    @FXML private TabPane tabPane;
    @FXML private Tab tabAutomatica;

    // LineChart<Number, Number>: grafico a linee con numeri sia sull'asse X che sull'asse Y
    @FXML private LineChart<Number, Number> graficoAuto;
    @FXML private LineChart<Number, Number> graficoManuale;

    @FXML private Circle ledRossoAuto, ledVerdeAuto, ledBluAuto;
    @FXML private Circle ledRossoManuale, ledVerdeManuale, ledBluManuale;

    @FXML private ToggleButton btnRosso, btnVerde, btnBlu;

    @FXML private Label lblValoreAuto, lblValoreManuale, lblStato;

    // una serie e' la lista dei punti (x, y) che il grafico disegna come linea
    // ne servono due con gli stessi punti perche' un oggetto JavaFX puo' stare in un solo grafico alla volta
    private final XYChart.Series<Number, Number> serieAuto = new XYChart.Series<>();
    private final XYChart.Series<Number, Number> serieManuale = new XYChart.Series<>();

    private int campione = 0;       // numero del prossimo valore ricevuto, usato come X nel grafico
    private int ultimoValore = -1;  // ultimo valore del trimmer ricevuto, -1 finche' non ne arriva nessuno
    private int ultimoInviato = -1; // ultimo byte inviato ad Arduino, -1 = mai inviato niente

    // chiamato in automatico da FXMLLoader dopo aver collegato tutti i campi @FXML
    @FXML
    public void initialize() {
        // collega ogni serie al suo grafico, da qui in poi aggiungere un punto alla serie lo disegna
        graficoAuto.getData().add(serieAuto);
        graficoManuale.getData().add(serieManuale);

        aggiornaGraficaLed(0);

        // selectedItemProperty() e' la scheda selezionata: addListener esegue la lambda ogni volta che cambia
        // obs = la proprieta' osservata, vecchia = scheda di prima, nuova = scheda appena selezionata
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, vecchia, nuova) -> {
            if (nuova == tabAutomatica) {
                // tornati in automatico applica subito le soglie all'ultimo valore invece di aspettare il prossimo
                if (ultimoValore >= 0) {
                    impostaLed(scegliLed(ultimoValore));
                }
            } else {
                // passati in manuale accende i LED come sono messi i ToggleButton
                onLedManuale();
            }
        });

        // istanza e' null se in App.start() la porta non si e' aperta: niente ricezione
        if (GestioneComunicazione.istanza == null) {
            lblStato.setText("Arduino non connesso");
            return;
        }
        lblStato.setText("Connesso, in attesa di dati...");
        avviaRicezione();
    }

    // crea e avvia un thread che legge in continuazione le righe mandate da Arduino
    // serve un thread separato perche' riceviRiga() resta bloccata finche' non arriva una riga:
    // sul thread di JavaFX la finestra si bloccherebbe
    private void avviaRicezione() {
        Thread ricezione = new Thread(() -> {
            try {
                String riga;
                // legge una riga alla volta finche' riceviRiga() non restituisce null (porta chiusa)
                while ((riga = GestioneComunicazione.istanza.riceviRiga()) != null) {
                    try {
                        // trim() toglie eventuali spazi o "\r" rimasti, parseInt converte il testo "512" nel numero 512
                        int valore = Integer.parseInt(riga.trim());
                        // la grafica si puo' modificare solo dal thread di JavaFX:
                        // Platform.runLater mette nuovoValore in coda e JavaFX lo esegue appena puo' nel suo thread
                        Platform.runLater(() -> nuovoValore(valore));
                    } catch (NumberFormatException e) {
                        // riga che non e' un numero, succede con la prima riga quando la porta si apre a meta' di un invio: viene ignorata
                    }
                }
            } catch (IOException e) {
                // la lettura fallisce se la porta viene chiusa (chiudi() in App.stop()) o se si stacca il cavo
            }
            Platform.runLater(() -> lblStato.setText("Connessione con Arduino chiusa"));
        });
        // un thread daemon viene terminato da Java quando finisce l'app, senza questo il programma resterebbe aperto
        ricezione.setDaemon(true);
        ricezione.start();
    }

    // eseguito nel thread di JavaFX (tramite Platform.runLater) per ogni valore arrivato da Arduino
    private void nuovoValore(int valore) {
        ultimoValore = valore;
        lblStato.setText("Connesso");
        lblValoreAuto.setText("Trimmer: " + valore);
        lblValoreManuale.setText("Trimmer: " + valore);

        aggiungiPunto(serieAuto, valore);
        aggiungiPunto(serieManuale, valore);
        campione++;

        // solo se e' selezionata la scheda Automatica sceglie i LED in base al valore, in manuale li decidono i ToggleButton
        if (tabPane.getSelectionModel().getSelectedItem() == tabAutomatica) {
            impostaLed(scegliLed(valore));
        }
    }

    // aggiunge il punto (campione, valore) alla serie e, oltre MAX_PUNTI, toglie il piu' vecchio
    // cosi' il grafico scorre (l'asse X non parte da 0 grazie a forceZeroInRange="false" nell'FXML)
    private void aggiungiPunto(XYChart.Series<Number, Number> serie, int valore) {
        serie.getData().add(new XYChart.Data<>(campione, valore));
        if (serie.getData().size() > MAX_PUNTI) {
            serie.getData().remove(0);
        }
    }

    // restituisce il bit del LED da accendere: da 682 in su rosso (pin 2), da 341 a 681 verde (pin 3), sotto 341 blu (pin 4)
    private int scegliLed(int valore) {
        if (valore >= SOGLIA_ALTA) {
            return LED_ROSSO;
        } else if (valore >= SOGLIA_BASSA) {
            return LED_VERDE;
        } else {
            return LED_BLU;
        }
    }

    // chiamato da tutti e tre i ToggleButton (onAction="#onLedManuale" nell'FXML) e dal listener delle schede
    // parte da 0 e con |= accende il bit di ogni pulsante premuto, es. verde + blu = 2 | 4 = 6 (110)
    @FXML
    protected void onLedManuale() {
        int maschera = 0;
        if (btnRosso.isSelected()) maschera |= LED_ROSSO;
        if (btnVerde.isSelected()) maschera |= LED_VERDE;
        if (btnBlu.isSelected())   maschera |= LED_BLU;
        impostaLed(maschera);
    }

    // maschera e' il valore restituito da scegliLed() oppure costruito in onLedManuale()
    // colora i cerchi e invia il byte ad Arduino solo se e' diverso dall'ultimo inviato,
    // cosi' in automatico non manda lo stesso comando 10 volte al secondo
    private void impostaLed(int maschera) {
        aggiornaGraficaLed(maschera);

        if (maschera == ultimoInviato || GestioneComunicazione.istanza == null) {
            return;
        }
        try {
            // (byte) converte l'int in un solo byte, quello che lo sketch legge con Serial.read()
            GestioneComunicazione.istanza.invia((byte) maschera);
            ultimoInviato = maschera;
        } catch (IOException e) {
            lblStato.setText("Errore di invio: " + e.getMessage());
        }
    }

    // maschera & LED_X e' diverso da 0 solo se il bit di quel LED e' a 1, cioe' se il LED e' acceso
    private void aggiornaGraficaLed(int maschera) {
        colora(ledRossoAuto, ledRossoManuale, (maschera & LED_ROSSO) != 0, Color.RED);
        colora(ledVerdeAuto, ledVerdeManuale, (maschera & LED_VERDE) != 0, Color.LIMEGREEN);
        colora(ledBluAuto,   ledBluManuale,   (maschera & LED_BLU)   != 0, Color.DODGERBLUE);
    }

    // riempie il cerchio dello stesso LED in entrambe le schede: col suo colore se acceso, con SPENTO se spento
    private void colora(Circle auto, Circle manuale, boolean acceso, Color colore) {
        Color c = acceso ? colore : SPENTO;
        auto.setFill(c);
        manuale.setFill(c);
    }
}
