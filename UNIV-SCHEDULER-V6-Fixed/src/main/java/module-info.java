module com.univ.univscheduler {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires java.sql;
    requires mysql.connector.j;
    requires jakarta.mail;
    requires com.google.protobuf;

    opens com.univ.univscheduler to javafx.fxml, javafx.base;
    exports com.univ.univscheduler;
    exports com.univ.univscheduler.ia;
    exports com.univ.univscheduler.db;
}
