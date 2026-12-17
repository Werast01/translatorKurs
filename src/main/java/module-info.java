module ru.kpr.translatorfinal {
    requires javafx.controls;
    requires javafx.fxml;


    opens ru.kpr.translatorfinal to javafx.fxml;
    exports ru.kpr.translatorfinal;
}