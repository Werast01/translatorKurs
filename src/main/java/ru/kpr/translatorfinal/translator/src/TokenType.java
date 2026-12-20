package ru.kpr.translatorfinal.translator.src;

public enum TokenType {
    // Ключевые слова
    DIM, AS, INTEGER, BYTE, FOR, TO, STEP, NEXT, MOD,
    // Идентификатор
    IDENTIFIER,
    // Целочисленная константа
    LITERAL,
    // Знаки операций
    PLUS, MINUS, MULTIPLY, INTEGER_DIVIDE, EQUAL,
    // Разделители
    COMMA, LPAREN, RPAREN,
    // Конец строки (# в грамматике)
    NEWLINE,
    // Конец файла ($ в грамматике)
    EOF
}
