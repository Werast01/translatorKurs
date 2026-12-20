package ru.kpr.translatorfinal.translator.src;

// атрибут выражения для семантики
public class Vyraj {
    private TokenType tip;  // INTEGER или BYTE
    private Integer konst;  // значение, если выражение - константа, иначе null

    public Vyraj(TokenType tip, Integer konst) {
        this.tip = tip;
        this.konst = konst;
    }

    public TokenType getTip() {
        return tip;
    }

    public void setTip(TokenType tip) {
        this.tip = tip;
    }

    public Integer getKonst() {
        return konst;
    }

    public void setKonst(Integer konst) {
        this.konst = konst;
    }
}
