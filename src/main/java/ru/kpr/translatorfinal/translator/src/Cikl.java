package ru.kpr.translatorfinal.translator.src;

// открытый цикл for: нужен до next for
public class Cikl {
    private final int nomer;      // номер для меток L<nomer>_start / L<nomer>_end
    private final int schetchik;  // ячейка счётчика
    private final int shag;       // служебная ячейка шага

    public Cikl(int nomer, int schetchik, int shag) {
        this.nomer = nomer;
        this.schetchik = schetchik;
        this.shag = shag;
    }

    public int getNomer() {
        return nomer;
    }
    public int getSchetchik() {
        return schetchik;
    }
    public int getShag() {
        return shag;
    }
}