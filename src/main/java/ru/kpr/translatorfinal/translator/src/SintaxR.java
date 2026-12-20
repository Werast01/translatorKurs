package ru.kpr.translatorfinal.translator.src;

import java.util.*;


public class SintaxR {
    public static final int OK = -1;
    static final int SEM = -2;
    private int metkacount;//счетчик номеров циклов
    private Deque<Cikl> cikly = new ArrayDeque<>(); // открытые циклы (для меток и С5, С6)
    private List<String> kod = new ArrayList<>();   // сгенерированные команды JVM
    private final List<Token> tokens;
    private final Deque<Integer> sost = new ArrayDeque<>();
    private final Deque<String> razb = new ArrayDeque<>();
    private final Deque<Object> atr = new ArrayDeque<Object>(); // атрибуты: токены, типы, Vyraj
    private int index;         // первый ещё не сдвинутый токен
    private boolean perehod;   // true - следующий шаг: переход по верхнему символу
    private Token errTok;
    private int errSost;
    private String errOzhid;   // что ожидалось в месте ошибки
    private Map<String, Perem> perems= new HashMap<>(); // таблица переменных, ключ - имя маленькими буквами
    private int peremcount = 1;      // номер следующей ячейки (0 занят под args)
    private String semOshibka = null; // текст семантической ошибки

    public SintaxR(Lexer lex) {
        lex.tokenize();  // повторный вызов безопасен
        tokens = lex.getTokens();
    }

    // Обозначение токена в грамматике
    static String simvol(TokenType t) {
        switch (t) {
            case DIM: return "Dim";
            case AS: return "As";
            case INTEGER: return "Integer";
            case BYTE: return "Byte";
            case FOR: return "for";
            case TO: return "to";
            case STEP: return "step";
            case NEXT: return "next";
            case MOD: return "mod";
            case IDENTIFIER: return "id";
            case LITERAL: return "lit";
            case PLUS: return "+";
            case MINUS: return "-";
            case MULTIPLY: return "*";
            case INTEGER_DIVIDE: return "\\";
            case EQUAL: return "=";
            case COMMA: return ",";
            case LPAREN: return "(";
            case RPAREN: return ")";
            case NEWLINE: return "#";
            case EOF: return "$";
            default: return t.name();
        }
    }

    // токен в сообщении об ошибке
    static String opisanie(Token t) {
        if (t.getType() == TokenType.EOF) return "конец файла";
        if (t.getType() == TokenType.NEWLINE) return "конец строки";
        return "'" + t.getValue() + "'";
    }

    // --- действия ---

    // Сдвиг: очередной токен переходит в стек разбора
    private void sdvig() {
        razb.push(simvol(tokens.get(index).getType()));
        atr.push(tokens.get(index));
        index++;
        perehod = true;
    }

    // Приведение: снять kol символов (и столько же состояний), положить нетерминал net
    private void priv(int kol, String net) {
        Object[] ch = new Object[kol];
        while (kol > 0) {
            razb.pop();
            sost.pop();
            ch[kol-1] = atr.pop();
            kol--;
        }
        razb.push(net);
        atr.push(deistvie(net, ch));
        perehod = true;
    }

    // С2: переменная должна быть описана
    void proverkaOpisana(Token imya) {
        if (!perems.containsKey(imya.getValue().toLowerCase())) {
            semOshibka = "Строка " + imya.getLine() + ", позиция " + imya.getColumn()
                    + ": переменная " + imya.getValue() + " не описана";
        }
    }

    // добавить команду в код
    private void emit(String komanda){
        kod.add(komanda);
    }

    public List<String> getKod() {
        return kod;
    }
    //передача чисел в код
    void pushKonst(int v){
        if (v == -1)                    emit("iconst_m1");
        else if (v>-1 && v<6)           emit("iconst_" + v);
        else if (v>-129 && v<128)       emit("bipush " + v);
        else if (v>-32769 && v<32768)   emit("sipush " + v);

    }

    // команда JVM для арифметической операции
    private void emitOperaciya(Token op) {
        switch (op.getType()) {
            case PLUS:           emit("iadd"); break;
            case MINUS:          emit("isub"); break;
            case MULTIPLY:       emit("imul"); break;
            case INTEGER_DIVIDE: emit("idiv"); break;
            case MOD:            emit("irem"); break;
        }
    }

    // k-й элемент стека атрибутов сверху (0 - вершина)
    private Object izSteka(int k) {
        Iterator<Object> it = atr.iterator();
        for (int j = 0; j < k; j++) it.next();
        return it.next();
    }
    //    семантика и генерация кода, вызывается при каждом приведении
    private Object deistvie(String net, Object[] ch) {
        switch (net) {
            case "<Тип>": // тип из описания
                return ((Token) ch[0]).getType();
            case "<спис_перем>":
                String key = "";
                Token imya = null;
                TokenType tip = null;
                if (ch.length == 3){
                    imya = (Token) ch[0];
                    tip = (TokenType) ch[2];

                } else if (ch.length == 5) {
                    imya = (Token) ch[2];
                    tip = (TokenType) ch[4];
                }
                key = imya.getValue().toLowerCase();
                if (perems.containsKey(key)) { // С1: повторное описание
                    semOshibka = "Строка " + imya.getLine() + ", позиция " + imya.getColumn()
                            + ": переменная " + imya.getValue() + " уже описана";
                }else{
                    perems.put(key, new Perem(tip, peremcount));
                    emit("iconst_0"); // переменная сначала равна 0
                    emit("istore " + peremcount);
                    peremcount++;
                }
                return net;
            case "<опер_присв>":
                proverkaOpisana((Token) ch[0]);
                Token tok = (Token) ch[0];
                Perem p = perems.get(tok.getValue().toLowerCase());
                if (p != null) {
                    // С5: счётчик открытого цикла менять нельзя
                    for (Cikl c : cikly) {
                        if (c.getSchetchik() == p.getNumber()){
                            semOshibka = "Строка " + tok.getLine() + ", позиция " + tok.getColumn()
                                    + ": переменная цикла " + tok.getValue() + " не может изменяться в теле цикла";
                            break;
                        }
                    }
                    // С7: константа справа должна влезать в тип переменной
                    Vyraj v = (Vyraj) ch[2];
                    if (v.getKonst()!= null) {
                        int max = (p.getTip() == TokenType.BYTE) ? 255 : 32767;
                        int min = (p.getTip() == TokenType.BYTE) ? 0 : -32768;
                        if (v.getKonst()>max || v.getKonst()< min){
                            semOshibka = "Строка " + tok.getLine() + ", позиция " + tok.getColumn()
                                    + ": значение " + v.getKonst() + " не помещается в тип переменной " + tok.getValue();
                        }
                    }
                    emit("istore " + p.getNumber());
                }
                return net;
            case "<for>": // конец цикла (D3)
                proverkaOpisana((Token) ch[1]);
                if (!cikly.isEmpty() && semOshibka == null) {
                    Cikl c = cikly.pop();
                    emit("iload " + c.getSchetchik());     // i = i + шаг
                    emit("iload " + c.getShag());
                    emit("iadd");
                    emit("istore " + c.getSchetchik());
                    emit("goto L" + c.getNomer() + "_start");
                    emit("L" + c.getNomer() + "_end:");
                }
                return net;
            case "<знач>":
                if (ch.length == 3) { // ( выраж ) - скобки тип не меняют
                    return ch[1];
                }
                // длина 1: id или lit;  длина 2: - id или - lit
                tok = (Token) ch[ch.length - 1];
                boolean minus = ch.length == 2;

                if (tok.getType() == TokenType.LITERAL) {   // lit или - lit
                    int znach = Integer.parseInt(tok.getValue());
                    if (minus) znach = -znach;
                    if (znach < -32768 || znach > 32767) { // С3: константа не больше Integer
                        semOshibka = "Строка " + tok.getLine() + ", позиция " + tok.getColumn()
                                + ": константа " + tok.getValue() + " не помещается в тип Integer";
                    }
                    TokenType t = (!minus && znach <= 255) ? TokenType.BYTE : TokenType.INTEGER;
                    pushKonst(znach);
                    return new Vyraj(t, znach);
                }
                proverkaOpisana(tok);
                p = perems.get(tok.getValue().toLowerCase());
                if (p == null) {                                    // не описана - ошибка уже записана
                    return new Vyraj(TokenType.INTEGER, null);
                }
                if (minus) {                                                // - id
                    emit("iload " + p.getNumber());
                    emit("ineg");
                    return new Vyraj(TokenType.INTEGER, null);
                }
                emit("iload " + p.getNumber());
                return new Vyraj(p.getTip(), null);                 // id
            case "<знач_мод>": // * \ mod, тип по большему операнду
                if (ch.length == 1) return ch[0];               // проводник
                Vyraj l = (Vyraj) ch[0];                        // левый операнд
                emitOperaciya((Token) ch[1]);
                Vyraj r = (Vyraj) ch[2];                        // правый операнд, ch[1] - токен операции
                TokenType t = (l.getTip() == TokenType.INTEGER || r.getTip() == TokenType.INTEGER)
                        ? TokenType.INTEGER : TokenType.BYTE;
                return new Vyraj(t, null);
            case "<выраж>": // + -, тип по большему операнду
                if (ch.length == 1) return ch[0];               // проводник
                l = (Vyraj) ch[0];                        // левый операнд
                emitOperaciya((Token) ch[1]);
                r = (Vyraj) ch[2];                        // правый операнд, ch[1] - токен операции
                t = (l.getTip() == TokenType.INTEGER || r.getTip() == TokenType.INTEGER)
                        ? TokenType.INTEGER : TokenType.BYTE;
                return new Vyraj(t, null);
            case "<шаг>":
                // 1) атрибут шага: без step - константа 1 (её надо положить на стек), иначе - выражение
                Vyraj v;
                if (ch.length == 0) {
                    pushKonst(1);
                    v = new Vyraj(TokenType.BYTE, 1);
                } else {
                    v = (Vyraj) ch[1];
                    if (v.getKonst() != null && v.getKonst() == 0) { // С4: шаг 0
                        tok = (Token) ch[0];
                        semOshibka = "Строка " + tok.getLine() + ", позиция " + tok.getColumn()
                                + ": шаг цикла равен нулю";
                    }
                }
                // 2) начало цикла (D1): значения на стеке, счётчик - 5-й элемент стека атрибутов
                Token id = (Token) izSteka(4);
                p = perems.get(id.getValue().toLowerCase());
                if (p != null) {                       // не описан - ошибка будет при <for>
                    // С6: цикл с таким счётчиком уже открыт
                    for (Cikl c : cikly) {
                        if (c.getSchetchik() == p.getNumber()){
                            semOshibka = "Строка " + id.getLine() + ", позиция " + id.getColumn()
                                    + ": цикл со счетчиком " + id.getValue() + " уже открыт";
                            break;
                        }
                    }
                    int nomer = ++metkacount;
                    int konec = peremcount++;          // служебные ячейки после всех переменных
                    int shag  = peremcount++;
                    emit("istore " + shag);            // шаг сверху - снимаем первым
                    emit("istore " + konec);
                    emit("istore " + p.getNumber());   // начало -> в счётчик
                    emit("L" + nomer + "_start:");
                    emit("iload " + p.getNumber());
                    emit("iload " + konec);
                    // шаг меньше 0 - выход если i < конца, иначе если i > конца
                    if (v.getKonst() != null && v.getKonst() < 0) emit("if_icmplt L" + nomer + "_end");
                    else emit("if_icmpgt L" + nomer + "_end");
                    cikly.push(new Cikl(nomer, p.getNumber(), shag));
                }
                return v;
            default:
                return net;
        }
    }
    // Переход в состояние nom
    private void perex(int nom) {
        sost.push(nom);
        perehod = false;
    }

    // --- проверки ---

    // Верхний символ стека разбора равен s
    private boolean verh(String s) {
        return s.equals(razb.peek());
    }

    // Текущий входной символ - один из перечисленных
    private boolean vhod(String... vars) {
        String v = simvol(tokens.get(index).getType());
        for (String s : vars) if (s.equals(v)) return true;
        return false;
    }

    // Ошибка в состоянии s: ozhid - что ожидалось.
    private int oshibka(int s, String ozhid) {
        errSost = s;
        errOzhid = ozhid;
        errTok = tokens.get(Math.min(perehod ? index - 1 : index, tokens.size() - 1));
        return s;
    }

    public String getOshibka() {
        if (semOshibka != null) return semOshibka;
        if (errTok == null) return "";
        return "Строка " + errTok.getLine() + ", позиция " + errTok.getColumn()
                + (errOzhid.startsWith("выражение") ? ": Ожидалось " : ": Ожидался ")
                + errOzhid + ", а встретился " + opisanie(errTok)
                + " (состояние " + errSost + ")";
    }

    // Разбор: -1 - программа верна, иначе номер состояния, в котором найдена ошибка
    public int prog() {
        sost.clear();
        razb.clear();
        atr.clear();
        perems.clear();
        kod.clear();
        metkacount = 0;
        cikly.clear();
        semOshibka = null;
        peremcount = 1;
        index = 0;
        perehod = false;
        errTok = null;
        sost.push(0);
        while (true) {
            if (semOshibka!= null){
                return SEM;
            }
            // После сдвига $ входных токенов больше нет - сдвигать нечего
            if (!perehod && index >= tokens.size() && !verh("$")) return oshibka(sost.peek(), "конец файла");
            switch (sost.peek()) {
            case 0:
                // <прога> ::= • <спис_опис> # <спис_опер> # $
                if (verh("<прога>")) return OK;  // конец разбора
                if (!perehod) {  // стек пуст (ε) - сдвиг первого символа
                    sdvig();
                    break;
                }
                if (verh("<спис_опис>")) {
                    perex(13);
                } else if (verh("<опис>")) {
                    perex(2);
                } else if (verh("Dim")) {
                    perex(1);
                } else return oshibka(0, "Dim");
                break;
            case 1:
                // <опис> ::= Dim • <спис_перем>
                if (!perehod) {
                    sdvig();
                } else if (verh("<спис_перем>")) {
                    perex(3);
                } else if (verh("id")) {
                    perex(4);
                } else return oshibka(1, "идентификатор");
                break;
            case 2:
                // <спис_опис> ::= <опис> •
                if (!perehod) {
                    priv(1, "<спис_опис>");
                } else return oshibka(2, "?");
                break;
            case 3:
                // <опис> ::= Dim <спис_перем> •
                // <спис_перем> ::= <спис_перем> • , id As <Тип>
                if (!perehod) {
                    if (vhod("#")) {
                        priv(2, "<опис>");
                    } else if (vhod(",")) {
                        sdvig();
                    } else return oshibka(3, "конец строки или ,");
                } else if (verh(",")) {
                    perex(9);
                } else return oshibka(3, ",");
                break;
            case 4:
                // <спис_перем> ::= id • As <Тип>
                if (!perehod) {
                    sdvig();
                } else if (verh("As")) {
                    perex(5);
                } else return oshibka(4, "As");
                break;
            case 5:
                // <спис_перем> ::= id As • <Тип>
                if (!perehod) {
                    sdvig();
                } else if (verh("<Тип>")) {
                    perex(6);
                } else if (verh("Integer")) {
                    perex(8);
                } else if (verh("Byte")) {
                    perex(7);
                } else return oshibka(5, "Integer или Byte");
                break;
            case 6:
                // <спис_перем> ::= id As <Тип> •
                if (!perehod) {
                    priv(3, "<спис_перем>");
                } else return oshibka(6, "?");
                break;
            case 7:
                // <Тип> ::= Byte •
                if (!perehod) {
                    priv(1, "<Тип>");
                } else return oshibka(7, "?");
                break;
            case 8:
                // <Тип> ::= Integer •
                if (!perehod) {
                    priv(1, "<Тип>");
                } else return oshibka(8, "?");
                break;
            case 9:
                // <спис_перем> ::= <спис_перем> , • id As <Тип>
                if (!perehod) {
                    sdvig();
                } else if (verh("id")) {
                    perex(10);
                } else return oshibka(9, "идентификатор");
                break;
            case 10:
                // <спис_перем> ::= <спис_перем> , id • As <Тип>
                if (!perehod) {
                    sdvig();
                } else if (verh("As")) {
                    perex(11);
                } else return oshibka(10, "As");
                break;
            case 11:
                // <спис_перем> ::= <спис_перем> , id As • <Тип>
                if (!perehod) {
                    sdvig();
                } else if (verh("<Тип>")) {
                    perex(12);
                } else if (verh("Integer")) {
                    perex(8);
                } else if (verh("Byte")) {
                    perex(7);
                } else return oshibka(11, "Integer или Byte");
                break;
            case 12:
                // <спис_перем> ::= <спис_перем> , id As <Тип> •
                if (!perehod) {
                    priv(5, "<спис_перем>");
                } else return oshibka(12, "?");
                break;
            case 13:
                // <прога> ::= <спис_опис> • # <спис_опер> # $
                // <спис_опис> ::= <спис_опис> • # <опис>
                if (!perehod) {
                    sdvig();
                } else if (verh("#")) {
                    perex(14);
                } else return oshibka(13, "конец строки");
                break;
            case 14:
                // <прога> ::= <спис_опис> # • <спис_опер> # $
                // <спис_опис> ::= <спис_опис> # • <опис>
                if (!perehod) {
                    sdvig();
                } else if (verh("<спис_опер>")) {
                    perex(15);
                } else if (verh("<опис>")) {
                    perex(16);
                } else if (verh("<опер>")) {
                    perex(17);
                } else if (verh("Dim")) {
                    perex(1);
                } else if (verh("<опер_присв>")) {
                    perex(18);
                } else if (verh("<for>")) {
                    perex(19);
                } else if (verh("id")) {
                    perex(20);
                } else if (verh("for")) {
                    perex(21);
                } else return oshibka(14, "Dim, идентификатор или for");
                break;
            case 15:
                // <прога> ::= <спис_опис> # <спис_опер> • # $
                // <спис_опер> ::= <спис_опер> • # <опер>
                if (!perehod) {
                    sdvig();
                } else if (verh("#")) {
                    perex(22);
                } else return oshibka(15, "конец строки");
                break;
            case 16:
                // <спис_опис> ::= <спис_опис> # <опис> •
                if (!perehod) {
                    priv(3, "<спис_опис>");
                } else return oshibka(16, "?");
                break;
            case 17:
                // <спис_опер> ::= <опер> •
                if (!perehod) {
                    priv(1, "<спис_опер>");
                } else return oshibka(17, "?");
                break;
            case 18:
                // <опер> ::= <опер_присв> •
                if (!perehod) {
                    priv(1, "<опер>");
                } else return oshibka(18, "?");
                break;
            case 19:
                // <опер> ::= <for> •
                if (!perehod) {
                    priv(1, "<опер>");
                } else return oshibka(19, "?");
                break;
            case 20:
                // <опер_присв> ::= id • = <выраж>
                if (!perehod) {
                    sdvig();
                } else if (verh("=")) {
                    perex(23);
                } else return oshibka(20, "=");
                break;
            case 21:
                // <for> ::= for • id = <выраж> to <выраж> <шаг> # <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("id")) {
                    perex(24);
                } else return oshibka(21, "идентификатор");
                break;
            case 22:
                // <прога> ::= <спис_опис> # <спис_опер> # • $
                // <спис_опер> ::= <спис_опер> # • <опер>
                if (!perehod) {
                    sdvig();
                } else if (verh("$")) {
                    perex(25);
                } else if (verh("<опер>")) {
                    perex(26);
                } else if (verh("<опер_присв>")) {
                    perex(18);
                } else if (verh("<for>")) {
                    perex(19);
                } else if (verh("id")) {
                    perex(20);
                } else if (verh("for")) {
                    perex(21);
                } else return oshibka(22, "конец файла, идентификатор или for");
                break;
            case 23:
                // <опер_присв> ::= id = • <выраж>
                if (!perehod) {
                    sdvig();
                } else if (verh("<выраж>")) {
                    perex(27);
                } else if (verh("<знач_мод>")) {
                    perex(28);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(23, "идентификатор, -, константа или (");
                break;
            case 24:
                // <for> ::= for id • = <выраж> to <выраж> <шаг> # <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("=")) {
                    perex(34);
                } else return oshibka(24, "=");
                break;
            case 25:
                // <прога> ::= <спис_опис> # <спис_опер> # $ •
                if (!perehod) {
                    priv(5, "<прога>");
                } else return oshibka(25, "?");
                break;
            case 26:
                // <спис_опер> ::= <спис_опер> # <опер> •
                if (!perehod) {
                    priv(3, "<спис_опер>");
                } else return oshibka(26, "?");
                break;
            case 27:
                // <опер_присв> ::= id = <выраж> •
                // <выраж> ::= <выраж> • + <знач_мод>
                // <выраж> ::= <выраж> • - <знач_мод>
                if (!perehod) {
                    if (vhod("#")) {
                        priv(3, "<опер_присв>");
                    } else if (vhod("+", "-")) {
                        sdvig();
                    } else return oshibka(27, "конец строки, + или -");
                } else if (verh("+")) {
                    perex(35);
                } else if (verh("-")) {
                    perex(36);
                } else return oshibka(27, "+ или -");
                break;
            case 28:
                // <выраж> ::= <знач_мод> •
                // <знач_мод> ::= <знач_мод> • mod <знач>
                // <знач_мод> ::= <знач_мод> • \ <знач>
                // <знач_мод> ::= <знач_мод> • * <знач>
                if (!perehod) {
                    if (vhod("#", ")", "+", "-", "step", "to")) {
                        priv(1, "<выраж>");
                    } else if (vhod("mod", "\\", "*")) {
                        sdvig();
                    } else return oshibka(28, "конец строки, ), +, -, step, to, mod, \\ или *");
                } else if (verh("mod")) {
                    perex(37);
                } else if (verh("\\")) {
                    perex(38);
                } else if (verh("*")) {
                    perex(39);
                } else return oshibka(28, "mod, \\ или *");
                break;
            case 29:
                // <знач_мод> ::= <знач> •
                if (!perehod) {
                    priv(1, "<знач_мод>");
                } else return oshibka(29, "?");
                break;
            case 30:
                // <знач> ::= id •
                if (!perehod) {
                    priv(1, "<знач>");
                } else return oshibka(30, "?");
                break;
            case 31:
                // <знач> ::= - • id
                // <знач> ::= - • lit
                if (!perehod) {
                    sdvig();
                } else if (verh("id")) {
                    perex(40);
                } else if (verh("lit")) {
                    perex(41);
                } else return oshibka(31, "идентификатор или константа");
                break;
            case 32:
                // <знач> ::= lit •
                if (!perehod) {
                    priv(1, "<знач>");
                } else return oshibka(32, "?");
                break;
            case 33:
                // <знач> ::= ( • <выраж> )
                if (!perehod) {
                    sdvig();
                } else if (verh("<выраж>")) {
                    perex(42);
                } else if (verh("<знач_мод>")) {
                    perex(28);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(33, "идентификатор, -, константа или (");
                break;
            case 34:
                // <for> ::= for id = • <выраж> to <выраж> <шаг> # <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("<выраж>")) {
                    perex(43);
                } else if (verh("<знач_мод>")) {
                    perex(28);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(34, "идентификатор, -, константа или (");
                break;
            case 35:
                // <выраж> ::= <выраж> + • <знач_мод>
                if (!perehod) {
                    sdvig();
                } else if (verh("<знач_мод>")) {
                    perex(44);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(35, "идентификатор, -, константа или (");
                break;
            case 36:
                // <выраж> ::= <выраж> - • <знач_мод>
                if (!perehod) {
                    sdvig();
                } else if (verh("<знач_мод>")) {
                    perex(45);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(36, "идентификатор, -, константа или (");
                break;
            case 37:
                // <знач_мод> ::= <знач_мод> mod • <знач>
                if (!perehod) {
                    sdvig();
                } else if (verh("<знач>")) {
                    perex(46);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(37, "идентификатор, -, константа или (");
                break;
            case 38:
                // <знач_мод> ::= <знач_мод> \ • <знач>
                if (!perehod) {
                    sdvig();
                } else if (verh("<знач>")) {
                    perex(47);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(38, "идентификатор, -, константа или (");
                break;
            case 39:
                // <знач_мод> ::= <знач_мод> * • <знач>
                if (!perehod) {
                    sdvig();
                } else if (verh("<знач>")) {
                    perex(48);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(39, "идентификатор, -, константа или (");
                break;
            case 40:
                // <знач> ::= - id •
                if (!perehod) {
                    priv(2, "<знач>");
                } else return oshibka(40, "?");
                break;
            case 41:
                // <знач> ::= - lit •
                if (!perehod) {
                    priv(2, "<знач>");
                } else return oshibka(41, "?");
                break;
            case 42:
                // <знач> ::= ( <выраж> • )
                // <выраж> ::= <выраж> • + <знач_мод>
                // <выраж> ::= <выраж> • - <знач_мод>
                if (!perehod) {
                    sdvig();
                } else if (verh(")")) {
                    perex(49);
                } else if (verh("+")) {
                    perex(35);
                } else if (verh("-")) {
                    perex(36);
                } else return oshibka(42, "), + или -");
                break;
            case 43:
                // <for> ::= for id = <выраж> • to <выраж> <шаг> # <спис_опер> # next for
                // <выраж> ::= <выраж> • + <знач_мод>
                // <выраж> ::= <выраж> • - <знач_мод>
                if (!perehod) {
                    sdvig();
                } else if (verh("to")) {
                    perex(50);
                } else if (verh("+")) {
                    perex(35);
                } else if (verh("-")) {
                    perex(36);
                } else return oshibka(43, "to, + или -");
                break;
            case 44:
                // <выраж> ::= <выраж> + <знач_мод> •
                // <знач_мод> ::= <знач_мод> • mod <знач>
                // <знач_мод> ::= <знач_мод> • \ <знач>
                // <знач_мод> ::= <знач_мод> • * <знач>
                if (!perehod) {
                    if (vhod("#", ")", "+", "-", "step", "to")) {
                        priv(3, "<выраж>");
                    } else if (vhod("mod", "\\", "*")) {
                        sdvig();
                    } else return oshibka(44, "конец строки, ), +, -, step, to, mod, \\ или *");
                } else if (verh("mod")) {
                    perex(37);
                } else if (verh("\\")) {
                    perex(38);
                } else if (verh("*")) {
                    perex(39);
                } else return oshibka(44, "mod, \\ или *");
                break;
            case 45:
                // <выраж> ::= <выраж> - <знач_мод> •
                // <знач_мод> ::= <знач_мод> • mod <знач>
                // <знач_мод> ::= <знач_мод> • \ <знач>
                // <знач_мод> ::= <знач_мод> • * <знач>
                if (!perehod) {
                    if (vhod("#", ")", "+", "-", "step", "to")) {
                        priv(3, "<выраж>");
                    } else if (vhod("mod", "\\", "*")) {
                        sdvig();
                    } else return oshibka(45, "конец строки, ), +, -, step, to, mod, \\ или *");
                } else if (verh("mod")) {
                    perex(37);
                } else if (verh("\\")) {
                    perex(38);
                } else if (verh("*")) {
                    perex(39);
                } else return oshibka(45, "mod, \\ или *");
                break;
            case 46:
                // <знач_мод> ::= <знач_мод> mod <знач> •
                if (!perehod) {
                    priv(3, "<знач_мод>");
                } else return oshibka(46, "?");
                break;
            case 47:
                // <знач_мод> ::= <знач_мод> \ <знач> •
                if (!perehod) {
                    priv(3, "<знач_мод>");
                } else return oshibka(47, "?");
                break;
            case 48:
                // <знач_мод> ::= <знач_мод> * <знач> •
                if (!perehod) {
                    priv(3, "<знач_мод>");
                } else return oshibka(48, "?");
                break;
            case 49:
                // <знач> ::= ( <выраж> ) •
                if (!perehod) {
                    priv(3, "<знач>");
                } else return oshibka(49, "?");
                break;
            case 50:
                // <for> ::= for id = <выраж> to • <выраж> <шаг> # <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("<выраж>")) {
                    perex(51);
                } else if (verh("<знач_мод>")) {
                    perex(28);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(50, "идентификатор, -, константа или (");
                break;
            case 51:
                // <for> ::= for id = <выраж> to <выраж> • <шаг> # <спис_опер> # next for
                // <выраж> ::= <выраж> • + <знач_мод>
                // <выраж> ::= <выраж> • - <знач_мод>
                if (!perehod) {
                    if (vhod("#")) {
                        priv(0, "<шаг>");
                    } else if (vhod("+", "-", "step")) {
                        sdvig();
                    } else return oshibka(51, "конец строки, +, - или step");
                } else if (verh("<шаг>")) {
                    perex(52);
                } else if (verh("+")) {
                    perex(35);
                } else if (verh("-")) {
                    perex(36);
                } else if (verh("step")) {
                    perex(53);
                } else return oshibka(51, "+, - или step");
                break;
            case 52:
                // <for> ::= for id = <выраж> to <выраж> <шаг> • # <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("#")) {
                    perex(54);
                } else return oshibka(52, "конец строки");
                break;
            case 53:
                // <шаг> ::= step • <выраж>
                if (!perehod) {
                    sdvig();
                } else if (verh("<выраж>")) {
                    perex(55);
                } else if (verh("<знач_мод>")) {
                    perex(28);
                } else if (verh("<знач>")) {
                    perex(29);
                } else if (verh("id")) {
                    perex(30);
                } else if (verh("-")) {
                    perex(31);
                } else if (verh("lit")) {
                    perex(32);
                } else if (verh("(")) {
                    perex(33);
                } else return oshibka(53, "идентификатор, -, константа или (");
                break;
            case 54:
                // <for> ::= for id = <выраж> to <выраж> <шаг> # • <спис_опер> # next for
                if (!perehod) {
                    sdvig();
                } else if (verh("<спис_опер>")) {
                    perex(56);
                } else if (verh("<опер>")) {
                    perex(17);
                } else if (verh("<опер_присв>")) {
                    perex(18);
                } else if (verh("<for>")) {
                    perex(19);
                } else if (verh("id")) {
                    perex(20);
                } else if (verh("for")) {
                    perex(21);
                } else return oshibka(54, "идентификатор или for");
                break;
            case 55:
                // <шаг> ::= step <выраж> •
                // <выраж> ::= <выраж> • + <знач_мод>
                // <выраж> ::= <выраж> • - <знач_мод>
                if (!perehod) {
                    if (vhod("#")) {
                        priv(2, "<шаг>");
                    } else if (vhod("+", "-")) {
                        sdvig();
                    } else return oshibka(55, "конец строки, + или -");
                } else if (verh("+")) {
                    perex(35);
                } else if (verh("-")) {
                    perex(36);
                } else return oshibka(55, "+ или -");
                break;
            case 56:
                // <for> ::= for id = <выраж> to <выраж> <шаг> # <спис_опер> • # next for
                // <спис_опер> ::= <спис_опер> • # <опер>
                if (!perehod) {
                    sdvig();
                } else if (verh("#")) {
                    perex(57);
                } else return oshibka(56, "конец строки");
                break;
            case 57:
                // <for> ::= for id = <выраж> to <выраж> <шаг> # <спис_опер> # • next for
                // <спис_опер> ::= <спис_опер> # • <опер>
                if (!perehod) {
                    sdvig();
                } else if (verh("next")) {
                    perex(58);
                } else if (verh("<опер>")) {
                    perex(26);
                } else if (verh("<опер_присв>")) {
                    perex(18);
                } else if (verh("<for>")) {
                    perex(19);
                } else if (verh("id")) {
                    perex(20);
                } else if (verh("for")) {
                    perex(21);
                } else return oshibka(57, "next, идентификатор или for");
                break;
            case 58:
                // <for> ::= for id = <выраж> to <выраж> <шаг> # <спис_опер> # next • for
                if (!perehod) {
                    sdvig();
                } else if (verh("for")) {
                    perex(59);
                } else return oshibka(58, "for");
                break;
            case 59:
                // <for> ::= for id = <выраж> to <выраж> <шаг> # <спис_опер> # next for •
                if (!perehod) {
                    priv(12, "<for>");
                } else return oshibka(59, "?");
                break;
                default:
                    return oshibka(sost.peek(), "?");
            }
        }
    }
}
