package ru.kpr.translatorfinal.translator.src;

// запись таблицы переменных
public class Perem {
    private TokenType tip; //integer или byte
    private int number;    // номер переменной

    public Perem(TokenType tip, int number) {
        this.tip = tip;
        this.number = number;
    }

    public TokenType getTip() {
        return tip;
    }
    public void setTip(TokenType tip) {
        this.tip = tip;
    }

    public int getNumber() {
        return number;
    }
    public void setNumber(int number) {
        this.number = number;
    }
}
