package com.mycompany.comunicazioneserialearduino_sacchiero;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;

public class App extends Application {

    // porta a cui e' collegato Arduino (in Arduino IDE: Strumenti -> Porta)
    private static final String PORTA = "COM4";
    // stessa velocita' di Serial.begin(9600) nello sketch, se sono diverse arrivano caratteri sbagliati
    private static final int BAUD_RATE = 9600;

    @Override
    public void start(Stage stage) throws IOException {
        // apre la porta e salva l'oggetto nella variabile statica istanza, cosi' il controller la trova senza riceverla come parametro
        // va fatto prima di caricare l'FXML perche' il caricamento chiama initialize() del controller, che legge gia' istanza
        try {
            GestioneComunicazione.istanza = new GestioneComunicazione(PORTA, BAUD_RATE);
        } catch (IOException e) {
            // porta inesistente o gia' aperta da un altro programma (es. Monitor Seriale): istanza resta null e l'app parte senza Arduino
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Errore");
            alert.setHeaderText(null);
            alert.setContentText(e.getMessage() + "\nL'app si apre lo stesso, ma senza Arduino.");
            alert.showAndWait();
        }

        // cerca principale.fxml nello stesso package di App dentro src/main/resources
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource("principale.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 700, 560);
        stage.setTitle("Trimmer e LED - Arduino");
        stage.setScene(scene);
        stage.show();
    }

    // metodo di Application che JavaFX chiama da solo quando l'app termina (chiusura della finestra)
    // chiude la porta, se no Windows la considera ancora occupata
    @Override
    public void stop() {
        if (GestioneComunicazione.istanza != null) {
            GestioneComunicazione.istanza.chiudi();
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
