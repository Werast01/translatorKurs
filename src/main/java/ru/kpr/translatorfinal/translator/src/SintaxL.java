package ru.kpr.translatorfinal.translator.src;

import java.util.List;

public class SintaxL {
    // Коды ошибок
    static final int OK = -1;
    static final int ERR_EOF = 10;          // после программы ожидался конец файла
    static final int ERR_NEWLINE = 20;      // ожидался конец строки (#)
    static final int ERR_POSLE_OPIS = 21;   // после описания ожидались Dim, id или for
    static final int ERR_POSLE_OPER = 22;   // после оператора ожидались id, for, next или конец файла
    static final int ERR_DIM = 30;          // ожидалось Dim
    static final int ERR_ID = 31;           // ожидался идентификатор
    static final int ERR_TIP = 32;          // ожидался тип Integer или Byte
    static final int ERR_AS = 33;           // ожидалось As
    static final int ERR_KONEC_OPIS = 34;   // в описании после типа ожидались «,» или конец строки
    static final int ERR_OPER = 40;         // ожидался оператор (присваивание или for)
    static final int ERR_RAVNO = 41;        // ожидалось =
    static final int ERR_OPERAND = 50;      // ожидался операнд
    static final int ERR_ZAKR = 51;         // нет «)»
    static final int ERR_LISHN_ZAKR = 52;   // лишняя «)» или другой символ после выражения
    static final int ERR_MINUS = 53;        // после унарного минуса нет id или константы
    static final int ERR_TO = 60;           // ожидалось to
    static final int ERR_NEXT = 61;         // ожидалось next
    static final int ERR_NEXT_FOR = 62;     // после next ожидалось for
    static final int ERR_SHAG = 63;         // после выражения в for ожидались step или конец строки

    Lexer lex;
    int index;
    private final List<Token> tokens;
    private Token errTok;   // токен, на котором обнаружена ошибка
    private int errCode;    // код первой обнаруженной ошибки

    public SintaxL(Lexer lex) {
        this.lex = lex;
        lex.tokenize();  // повторный вызов безопасен
        tokens = lex.getTokens();
        index = 0;
    }

    // Запуск разбора: -1 - программа верна, иначе код ошибки
    public int razbor() {
        index = 0;
        errTok = null;
        return proga();
    }

    // Текст ошибки с местом в исходном файле (после razbor() с ошибкой)
    public String getOshibka() {
        if (errTok == null) return "";
        return "Строка " + errTok.getLine() + ", позиция " + errTok.getColumn()
                + ": " + soobshenie(errCode) + ", а встретился " + opisanie(errTok) + " (код " + errCode + ")";
    }

    // Как показать токен в сообщении об ошибке
    static String opisanie(Token t) {
        if (t.getType() == TokenType.EOF) return "конец файла";
        if (t.getType() == TokenType.NEWLINE) return "конец строки";
        return "'" + t.getValue() + "'";
    }

    static String soobshenie(int kod) {
        switch (kod) {
            case ERR_EOF: return "Ожидался конец файла";
            case ERR_NEWLINE: return "Ожидался конец строки";
            case ERR_POSLE_OPIS: return "Ожидался Dim, идентификатор или for";
            case ERR_POSLE_OPER: return "Ожидался идентификатор, for, next или конец файла";
            case ERR_DIM: return "Ожидался Dim";
            case ERR_ID: return "Ожидался идентификатор";
            case ERR_TIP: return "Ожидался Integer или Byte";
            case ERR_AS: return "Ожидался As";
            case ERR_KONEC_OPIS: return "Ожидалась «,» или конец строки";
            case ERR_OPER: return "Ожидался идентификатор или for";
            case ERR_RAVNO: return "Ожидался «=»";
            case ERR_OPERAND: return "Ожидался операнд (идентификатор, константа, «(» или «-»)";
            case ERR_ZAKR: return "Ожидалась «)» или знак операции";
            case ERR_LISHN_ZAKR: return "Ожидался знак операции или конец выражения";
            case ERR_MINUS: return "Ожидался идентификатор или константа";
            case ERR_TO: return "Ожидался to";
            case ERR_NEXT: return "Ожидался next";
            case ERR_NEXT_FOR: return "Ожидался for";
            case ERR_SHAG: return "Ожидался step или конец строки";
            default: return "Синтаксическая ошибка";
        }
    }

    // --- вспомогательное ---

    // Тип текущего токена
    private TokenType tek() {
        return sled(0);
    }

    // Тип токена на k позиций впереди - нужен для выбора по двум символам (LL(2)).
    // За концом списка - последний токен (EOF), чтобы не выйти за границу
    private TokenType sled(int k) {
        int i = Math.min(index + k, tokens.size() - 1);
        return tokens.get(i).getType();
    }

    // Если текущий токен нужного типа - забираем его, иначе ошибка с кодом kod
    private int zhdem(TokenType tip, int kod) {
        if (tek() != tip) return oshibka(kod);
        index++;
        return OK;
    }

    // Запоминаем место ошибки; код возвращается вверх по цепочке вызовов
    private int oshibka(int kod) {
        if (errTok == null) {
            errTok = tokens.get(Math.min(index, tokens.size() - 1));
            errCode = kod;
        }
        return kod;
    }

    // --- нетерминалы ---

    // <прога> ::= <спис_опис> # <спис_опер> # $
    int proga() {
        int kod;
        if ((kod = spisOpis()) != OK) return kod;
        if ((kod = zhdem(TokenType.NEWLINE, ERR_NEWLINE)) != OK) return kod;
        if ((kod = spisOper()) != OK) return kod;
        if ((kod = zhdem(TokenType.NEWLINE, ERR_NEWLINE)) != OK) return kod;
        return zhdem(TokenType.EOF, ERR_EOF);
    }

    // <спис_опис> ::= <опис> <х-опис>
    int spisOpis() {
        int kod = opis();
        if (kod != OK) return kod;
        return xOpis();
    }

    // <х-опис> ::= # <опис> <х-опис> | ε
    int xOpis() {
        if (tek() != TokenType.NEWLINE) return oshibka(ERR_NEWLINE);
        TokenType vtoroy = sled(1);
        if (vtoroy == TokenType.DIM) {
            index++;  // #
            int kod = opis();
            if (kod != OK) return kod;
            return xOpis();
        }
        if (vtoroy == TokenType.IDENTIFIER || vtoroy == TokenType.FOR) return OK;  // ε
        index++;
        return oshibka(ERR_POSLE_OPIS);
    }

    // <опис> ::= Dim <спис_перем>
    int opis() {
        int kod = zhdem(TokenType.DIM, ERR_DIM);
        if (kod != OK) return kod;
        return spisPerem();
    }

    // <спис_перем> ::= id As <Тип> <х-перем>
    int spisPerem() {
        int kod = perem();
        if (kod != OK) return kod;
        return xPerem();
    }

    // Общая часть <спис_перем> и <х-перем>: id As <Тип>
    private int perem() {
        int kod;
        if ((kod = zhdem(TokenType.IDENTIFIER, ERR_ID)) != OK) return kod;
        if ((kod = zhdem(TokenType.AS, ERR_AS)) != OK) return kod;
        return tip();
    }

    // <х-перем> ::= , id As <Тип> <х-перем> | ε   (ε - по FOLLOW = { # })
    int xPerem() {
        if (tek() == TokenType.COMMA) {
            index++;
            int kod = perem();
            if (kod != OK) return kod;
            return xPerem();
        }
        if (tek() == TokenType.NEWLINE) return OK;
        return oshibka(ERR_KONEC_OPIS);
    }

    // <Тип> ::= Integer | Byte
    int tip() {
        if (tek() != TokenType.BYTE && tek() != TokenType.INTEGER) return oshibka(ERR_TIP);
        index++;
        return OK;
    }

    // <спис_опер> ::= <опер> <х-опер>
    int spisOper() {
        int kod = oper();
        if (kod != OK) return kod;
        return xOper();
    }

    // <х-опер> ::= # <опер> <х-опер> | ε
    int xOper() {
        if (tek() != TokenType.NEWLINE) return oshibka(ERR_NEWLINE);
        TokenType vtoroy = sled(1);
        if (vtoroy == TokenType.IDENTIFIER || vtoroy == TokenType.FOR) {
            index++;  // #
            int kod = oper();
            if (kod != OK) return kod;
            return xOper();
        }
        if (vtoroy == TokenType.EOF || vtoroy == TokenType.NEXT) return OK;  // ε
        index++;
        return oshibka(ERR_POSLE_OPER);
    }

    // <опер> ::= <опер_присв> | <for>
    int oper() {
        if (tek() == TokenType.IDENTIFIER) return operPrisv();
        if (tek() == TokenType.FOR) return forOper();
        return oshibka(ERR_OPER);
    }

    // <опер_присв> ::= id = <выраж>
    int operPrisv() {
        int kod;
        if ((kod = zhdem(TokenType.IDENTIFIER, ERR_ID)) != OK) return kod;
        if ((kod = zhdem(TokenType.EQUAL, ERR_RAVNO)) != OK) return kod;
        return vyraj();
    }

    // <выраж> ::= <знач_мод> <х-выраж>
    int vyraj() {
        int kod = znachMod();
        if (kod != OK) return kod;
        return xVyraj();
    }

    // <х-выраж> ::= + <знач_мод> <х-выраж> | - <знач_мод> <х-выраж> | ε
    int xVyraj() {
        if (tek() == TokenType.PLUS || tek() == TokenType.MINUS) {
            index++;
            int kod = znachMod();
            if (kod != OK) return kod;
            return xVyraj();
        }
        return konecVyraj();
    }

    // <знач_мод> ::= <знач> <х-знач_мод>
    int znachMod() {
        int kod = znach();
        if (kod != OK) return kod;
        return xZnachMod();
    }

    // <х-знач_мод> ::= mod <знач> <х-знач_мод> | \ ... | * ... | ε
    int xZnachMod() {
        TokenType t = tek();
        if (t == TokenType.MOD || t == TokenType.INTEGER_DIVIDE || t == TokenType.MULTIPLY) {
            index++;
            int kod = znach();
            if (kod != OK) return kod;
            return xZnachMod();
        }
        if (t == TokenType.PLUS || t == TokenType.MINUS) return OK;  // ε, дальше разберёт <х-выраж>
        return konecVyraj();
    }

    // ε в хвостах выражения: дальше должен быть символ из FOLLOW(<выраж>) = { # ) to step }
    private int konecVyraj() {
        TokenType t = tek();
        if (t == TokenType.NEWLINE || t == TokenType.RPAREN
                || t == TokenType.TO || t == TokenType.STEP) return OK;
        return oshibka(ERR_LISHN_ZAKR);
    }

    // <знач> ::= id | lit | ( <выраж> ) | - id | - lit
    int znach() {
        TokenType t = tek();
        if (t == TokenType.IDENTIFIER || t == TokenType.LITERAL) {
            index++;
            return OK;
        }
        if (t == TokenType.LPAREN) {
            index++;
            int kod = vyraj();
            if (kod != OK) return kod;
            return zhdem(TokenType.RPAREN, ERR_ZAKR);
        }
        if (t == TokenType.MINUS) {
            index++;
            if (tek() != TokenType.IDENTIFIER && tek() != TokenType.LITERAL) return oshibka(ERR_MINUS);
            index++;
            return OK;
        }
        return oshibka(ERR_OPERAND);
    }

    // <for> ::= for id = <выраж> to <выраж> <шаг> # <спис_опер> # next for
    int forOper() {
        int kod;
        if ((kod = zhdem(TokenType.FOR, ERR_OPER)) != OK) return kod;
        if ((kod = zhdem(TokenType.IDENTIFIER, ERR_ID)) != OK) return kod;
        if ((kod = zhdem(TokenType.EQUAL, ERR_RAVNO)) != OK) return kod;
        if ((kod = vyraj()) != OK) return kod;
        if ((kod = zhdem(TokenType.TO, ERR_TO)) != OK) return kod;
        if ((kod = vyraj()) != OK) return kod;
        if ((kod = shag()) != OK) return kod;
        if ((kod = zhdem(TokenType.NEWLINE, ERR_NEWLINE)) != OK) return kod;
        if ((kod = spisOper()) != OK) return kod;
        if ((kod = zhdem(TokenType.NEWLINE, ERR_NEWLINE)) != OK) return kod;
        if ((kod = zhdem(TokenType.NEXT, ERR_NEXT)) != OK) return kod;
        return zhdem(TokenType.FOR, ERR_NEXT_FOR);
    }

    // <шаг> ::= step <выраж> | ε   (ε - по FOLLOW = { # })
    int shag() {
        if (tek() == TokenType.STEP) {
            index++;
            return vyraj();
        }
        if (tek() == TokenType.NEWLINE) return OK;
        return oshibka(ERR_SHAG);
    }
}
