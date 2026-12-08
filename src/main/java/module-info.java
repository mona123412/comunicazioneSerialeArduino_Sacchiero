module com.mycompany.comunicazioneserialearduino_sacchiero {
    requires javafx.controls;
    requires javafx.fxml;
    // libreria jSerialComm (dipendenza nel pom.xml), fornisce la classe SerialPort usata in GestioneComunicazione
    requires com.fazecast.jSerialComm;

    // permette a FXMLLoader di accedere ai campi e metodi privati con @FXML del controller
    opens com.mycompany.comunicazioneserialearduino_sacchiero to javafx.fxml;
    exports com.mycompany.comunicazioneserialearduino_sacchiero;
}
