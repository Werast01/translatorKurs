package ru.kpr.translatorfinal;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import ru.kpr.translatorfinal.translator.src.Lexer;
import ru.kpr.translatorfinal.translator.src.SintaxR;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class MainController {
    @FXML
    private Label fileLabel;
    @FXML
    private TextArea programArea; // текст программы
    @FXML
    private TextArea codeArea;    // байткод
    @FXML
    private TextArea errorArea;   // ошибки

    private File file; // открытый файл

    @FXML
    protected void onLoad() {
        File f = fileChooser("Загрузить программу").showOpenDialog(programArea.getScene().getWindow());
        if (f == null) return; // нажали «Отмена»
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (text.startsWith("\uFEFF")) text = text.substring(1); // метка BOM от Блокнота
            programArea.setText(text);
            codeArea.clear();
            errorArea.clear();
            setFile(f);
        } catch (IOException e) {
            errorArea.setText("Не удалось прочитать файл: " + e.getMessage());
        }
    }

    @FXML
    protected void onSave() {
        File f = fileChooser("Сохранить программу").showSaveDialog(programArea.getScene().getWindow());
        if (f == null) return;
        try {
            // TextArea хранит переводы строк как \n, в файл пишем принятые в системе
            String text = programArea.getText().replace("\n", System.lineSeparator());
            Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            errorArea.clear();
            setFile(f);
        } catch (IOException e) {
            errorArea.setText("Не удалось сохранить файл: " + e.getMessage());
        }
    }

    @FXML
    protected void onTranslate() {
        codeArea.clear(); // чтобы при ошибке не остался старый код
        Lexer lexer = new Lexer(programArea.getText());
        lexer.tokenize();
        // с лексическими ошибками синтаксический разбор не запускаем
        if (!lexer.getErrors().isEmpty()) {
            errorArea.setText("Лексические ошибки:\n" + String.join("\n", lexer.getErrors()));
            return;
        }
        SintaxR lr = new SintaxR(lexer);
        if (lr.prog() != SintaxR.OK) {
            errorArea.setText(lr.getOshibka());
            return;
        }
        codeArea.setText(String.join("\n", lr.getKod()));
        errorArea.setText("Ошибок нет");
    }

    private FileChooser fileChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Текстовые файлы (*.txt)", "*.txt"),
                new FileChooser.ExtensionFilter("Все файлы", "*.*"));
        if (file != null) {
            chooser.setInitialDirectory(file.getParentFile());
            chooser.setInitialFileName(file.getName());
        }
        return chooser;
    }

    private void setFile(File f) {
        file = f;
        fileLabel.setText(f.getPath());
    }
}
