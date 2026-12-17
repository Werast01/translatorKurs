package ru.kpr.translatorfinal.translator.src;

public class Token {
    private final TokenType type;
    private final String value;
    private final int line;    // строка (с 1)
    private final int column;  // позиция в строке (с 1)

    public Token(TokenType type, String value, int line, int column) {
        this.type = type;
        this.value = value;
        this.line = line;
        this.column = column;
    }

    public TokenType getType() { return type; }
    public String getValue() { return value; }
    public int getLine() { return line; }
    public int getColumn() { return column; }

    @Override
    public String toString() {
        return String.format("Token{type=%s, value='%s', line=%d, col=%d}", type, value, line, column);
    }
}
