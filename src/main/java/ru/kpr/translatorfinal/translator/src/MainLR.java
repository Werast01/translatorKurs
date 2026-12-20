package ru.kpr.translatorfinal.translator.src;

import java.io.IOException;
import java.nio.charset.*;
import java.nio.file.*;

public class MainLR {
    public static void main(String[] args) throws IOException {
        Lexer lexer = Lexer.fromFile(Paths.get(args.length > 0 ? args[0] : "example.txt"));
        lexer.tokenize();
        // с лексическими ошибками синтаксический разбор не запускаем
        if (!lexer.getErrors().isEmpty()) {
            System.out.println("Лексические ошибки:");
            for (String e : lexer.getErrors()) System.out.println("  " + e);
            return;
        }
        SintaxR lr = new SintaxR(lexer);
        if (lr.prog() != SintaxR.OK) {
            System.out.println(lr.getOshibka());
            return;
        }
        System.out.println("Программа синтаксически верна.");
        for (String k : lr.getKod()) System.out.println(k);
        String vhod = args.length > 0 ? args[0] : "example.txt";
        Path vyhod = Paths.get(vhod.replace(".txt", "_kod.vbk"));
        Files.write(vyhod, lr.getKod(), StandardCharsets.UTF_8);
        System.out.println("Код записан в " + vyhod);
    }
}
