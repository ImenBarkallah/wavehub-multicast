module Multicast {
    requires java.desktop;
    requires javafx.controls;
    requires javafx.fxml;

    opens Multicast to javafx.fxml;
    exports Multicast;
}
