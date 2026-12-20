package ru.kpr.translatorfinal.translator.src;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Lexer {

    private static final int MAX_ID = 20;      // значимая длина идентификатора
    private static final int MAX_LIT = 65535;  // наибольшая числовая константа

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    private static final Map<Character, TokenType> SYMBOLS = new HashMap<>();
    static {
        KEYWORDS.put("dim", TokenType.DIM);
        KEYWORDS.put("as", TokenType.AS);
        KEYWORDS.put("integer", TokenType.INTEGER);
        KEYWORDS.put("byte", TokenType.BYTE);
        KEYWORDS.put("for", TokenType.FOR);
        KEYWORDS.put("to", TokenType.TO);
        KEYWORDS.put("step", TokenType.STEP);
        KEYWORDS.put("next", TokenType.NEXT);
        KEYWORDS.put("mod", TokenType.MOD);

        SYMBOLS.put('+', TokenType.PLUS);
        SYMBOLS.put('-', TokenType.MINUS);
        SYMBOLS.put('*', TokenType.MULTIPLY);
        SYMBOLS.put('\\', TokenType.INTEGER_DIVIDE);
        SYMBOLS.put('=', TokenType.EQUAL);
        SYMBOLS.put(',', TokenType.COMMA);
        SYMBOLS.put('(', TokenType.LPAREN);
        SYMBOLS.put(')', TokenType.RPAREN);
    }

    private final String src;
    private int pos = 0;   // позиция в тексте
    private int line = 1;  // строка (с 1)
    private int col = 1;   // позиция в строке (с 1)
    private boolean done = false;

    private final List<Token> tokens = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    public Lexer(String src) {
        this.src = src;
    }

    public static Lexer fromFile(Path path) throws IOException {
        String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);  // метка BOM от Блокнота
        return new Lexer(text);
    }

    public List<Token> getTokens() { return Collections.unmodifiableList(tokens); }
    public List<String> getErrors() { return Collections.unmodifiableList(errors); }

    public void tokenize() {
        if (done) return;  // повторный вызов не дублирует токены
        done = true;
        while (pos < src.length()) {
            char c = tekSim();
            if (c == ' ' || c == '\t') sdvig();
            else if (c == '\r' || c == '\n') konecStroki();
            else if (c == '\'') propKomm();
            else if (bukva(c) || c == '_') slovo();
            else if (cifra(c)) chislo();
            else if (SYMBOLS.containsKey(c)) znak();
            else {
                oshibka(line, col, "неизвестный символ '" + c + "'");
                sdvig();
            }
        }
        // Грамматика требует «# $» в конце: если файл не кончается переводом строки, добавляем его
        if (!tokens.isEmpty() && poslTip() != TokenType.NEWLINE) dobavit(TokenType.NEWLINE, "\\n", line, col);
        dobavit(TokenType.EOF, "", line, col);
    }

    // --- Чтение текста ---

    private char tekSim() {
        return pos < src.length() ? src.charAt(pos) : '\0';
    }

    private char sledSim() {
        return pos + 1 < src.length() ? src.charAt(pos + 1) : '\0';
    }

    private void sdvig() {
        pos++;
        col++;
    }

    private static boolean bukva(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');  // в алфавите языка только латиница
    }

    private static boolean cifra(char c) {
        return c >= '0' && c <= '9';
    }

    private TokenType poslTip() {
        return tokens.isEmpty() ? null : tokens.get(tokens.size() - 1).getType();
    }

    private void dobavit(TokenType type, String value, int l, int c) {
        tokens.add(new Token(type, value, l, c));
    }

    private void oshibka(int l, int c, String msg) {
        errors.add("Строка " + l + ", позиция " + c + ": " + msg);
    }

    // --- Распознавание лексем ---

    // Конец строки: \n, \r\n (Windows) или \r. Пустые строки и строки из одного
    // комментария не дают лишних токенов: несколько концов строк подряд = один NEWLINE
    private void konecStroki() {
        if (!tokens.isEmpty() && poslTip() != TokenType.NEWLINE) dobavit(TokenType.NEWLINE, "\\n", line, col);
        if (tekSim() == '\r' && sledSim() == '\n') pos++;
        pos++;
        line++;
        col = 1;
    }

    // Комментарий: от ' до конца строки
    private void propKomm() {
        while (pos < src.length() && tekSim() != '\n' && tekSim() != '\r') sdvig();
    }

    // Идентификатор или ключевое слово
    private void slovo() {
        int l = line, c = col, start = pos;
        while (pos < src.length() && (bukva(tekSim()) || cifra(tekSim()) || tekSim() == '_')) sdvig();
        String text = src.substring(start, pos);

        TokenType kw = KEYWORDS.get(text.toLowerCase(Locale.ROOT));
        if (kw != null) {
            dobavit(kw, text, l, c);
            return;
        }
        if (text.length() > MAX_ID) {
            oshibka(l, c, "идентификатор '" + text + "' длиннее " + MAX_ID + " символов, лишнее отброшено");
            text = text.substring(0, MAX_ID);
        }
        dobavit(TokenType.IDENTIFIER, text, l, c);
    }

    // Целочисленная константа без знака
    private void chislo() {
        int l = line, c = col, start = pos;
        while (pos < src.length() && cifra(tekSim())) sdvig();

        // Буквы сразу после цифр (12abc) - ошибка, а не число и идентификатор подряд
        if (bukva(tekSim()) || tekSim() == '_') {
            while (pos < src.length() && (bukva(tekSim()) || cifra(tekSim()) || tekSim() == '_')) sdvig();
            oshibka(l, c, "неверная константа '" + src.substring(start, pos) + "'");
            return;
        }

        String text = src.substring(start, pos);
        String digits = text.replaceFirst("^0+(?=.)", "");  // ведущие нули не влияют на значение
        // Длину проверяем до разбора, чтобы очень длинное число не вызвало переполнения
        if (digits.length() > 5 || Integer.parseInt(digits) > MAX_LIT) {
            oshibka(l, c, "константа '" + text + "' вне диапазона 0.." + MAX_LIT);
            return;
        }
        dobavit(TokenType.LITERAL, text, l, c);
    }

    // Знак операции или разделитель
    private void znak() {
        char c = tekSim();
        dobavit(SYMBOLS.get(c), String.valueOf(c), line, col);
        sdvig();
    }
}
