package ru.kpr.translatorfinal.translator.src;

import java.io.IOException;
import java.nio.file.Paths;

// Запуск: java MainLL файл.txt - лексический, затем нисходящий синтаксический анализ
public class MainLL {
    public static void main(String[] args) throws IOException {
        Lexer lexer = Lexer.fromFile(Paths.get(args.length > 0 ? args[0] : "example.txt"));
        lexer.tokenize();
        // с лексическими ошибками синтаксический разбор не запускаем
        if (!lexer.getErrors().isEmpty()) {
            System.out.println("Лексические ошибки:");
            for (String e : lexer.getErrors()) System.out.println("  " + e);
            return;
        }
        SintaxL ll = new SintaxL(lexer);
        if (ll.razbor() != SintaxL.OK) {
            System.out.println(ll.getOshibka());
            return;
        }
        System.out.println("Программа синтаксически верна.");
    }
}
