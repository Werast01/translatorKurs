package ru.kpr.translatorfinal.translator.src;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        Path path = Paths.get(args.length > 0 ? args[0] : "example.txt");

        try {
            Lexer lexer = Lexer.fromFile(path);
            lexer.tokenize();

            List<Token> tokens = lexer.getTokens();
            List<String> errors = lexer.getErrors();

            System.out.printf("%-20s %-20s %-6s %-6s%n", "ТИП", "ЗНАЧЕНИЕ", "СТРОКА", "ПОЗИЦИЯ");
            for (Token t : tokens) {
                System.out.printf("%-20s %-20s %-6d %-6d%n",
                        t.getType(), escape(t.getValue()), t.getLine(), t.getColumn());
            }
            System.out.println("Всего токенов: " + tokens.size());

            if (errors.isEmpty()) {
                System.out.println("Лексических ошибок не обнаружено.");
            } else {
                System.out.println();
                System.out.println("ЛЕКСИЧЕСКИЕ ОШИБКИ (" + errors.size() + "):");
                for (String err : errors) {
                    System.out.println("  " + err);
                }
            }
        } catch (IOException e) {
            System.err.println("Ошибка чтения файла: " + e.getMessage());
        }
    }

    // Управляющие символы выводим видимыми, чтобы не ломать таблицу
    private static String escape(String s) {
        return s.replace("\n", "\\n").replace("\t", "\\t");
    }
}
