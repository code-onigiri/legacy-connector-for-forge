package dev.modding.legacyconnector.compat.kubejs.zen;

import java.util.ArrayList;
import java.util.List;

import dev.modding.legacyconnector.compat.kubejs.zen.ZenAst.*;
import dev.modding.legacyconnector.compat.kubejs.zen.ZenLexer.Kind;
import dev.modding.legacyconnector.compat.kubejs.zen.ZenLexer.Token;

/**
 * Recursive-descent parser for ZenScript with the operator precedence of the original ZenScript parser (assignment, ternary,
 * {@code ||}, {@code &&}, {@code |}, {@code ^}, {@code &}, comparisons and {@code in}/{@code has}/{@code instanceof},
 * {@code + - ~}, {@code * / %}, unary, postfix). A statement that does not parse becomes {@link Bad} plus a diagnostic and
 * parsing goes on after it.
 */
final class ZenParser {

    private static final class ParseError extends RuntimeException {
        final int line;
        /** The statement ended at a line break without ';': it ends there and parsing goes on with the next line. */
        final boolean endsAtLineBreak;

        ParseError(int line, String message) {
            this(line, message, false);
        }

        ParseError(int line, String message, boolean endsAtLineBreak) {
            super(message, null, false, false);
            this.line = line;
            this.endsAtLineBreak = endsAtLineBreak;
        }
    }

    private final ZenLexer lexer;
    private final List<ZenTranslator.Diagnostic> diagnostics;
    private final List<Token> buffer = new ArrayList<>();
    private int statements;

    private ZenParser(String source, List<ZenTranslator.Diagnostic> diagnostics) {
        this.lexer = new ZenLexer(source);
        this.diagnostics = diagnostics;
    }

    static ZenAst.File parse(String source, List<ZenTranslator.Diagnostic> diagnostics) {
        ZenParser p = new ZenParser(source, diagnostics);
        List<Stmt> body = new ArrayList<>();
        while (p.peek().kind() != Kind.EOF) {
            body.add(p.statement());
        }
        return new ZenAst.File(body, p.lexer.preprocessors(), p.statements);
    }

    // ---- token stream ----

    private Token peek() {
        return peek(0);
    }

    private Token peek(int n) {
        while (buffer.size() <= n) {
            buffer.add(lexer.next());
        }
        return buffer.get(n);
    }

    private Token next() {
        Token t = peek();
        buffer.remove(0);
        lastEnd = t.end();
        return t;
    }

    private boolean at(String s) {
        return peek().is(s);
    }

    private boolean accept(String s) {
        if (at(s)) {
            next();
            return true;
        }
        return false;
    }

    private Token expect(String s) {
        if (!at(s)) {
            throw error(peek(), "expected '" + s + "'");
        }
        return next();
    }

    private String ident() {
        Token t = peek();
        if (t.kind() != Kind.IDENT) {
            throw error(t, "expected a name");
        }
        return next().text();
    }

    private ParseError error(Token t, String message) {
        String found = t.kind() == Kind.ERROR ? t.text() : "found '" + t.text() + "'";
        return new ParseError(t.line(), message + ", " + found);
    }

    private void resync(int offset) {
        buffer.clear();
        lexer.reset(offset);
    }

    private Pos pos(Token start) {
        return new Pos(start.line(), start.start(), lastEnd);
    }

    private int lastEnd;

    private Token consume() {
        return next();
    }

    // ---- statements ----

    private Stmt statement() {
        Token start = peek();
        statements++;
        try {
            return statementInner(start);
        } catch (ParseError e) {
            diagnostics.add(new ZenTranslator.Diagnostic(e.line, "parse error: " + e.getMessage()));
            int end = e.endsAtLineBreak ? lastEnd : recover(start);
            return new Bad(new Pos(start.line(), start.start(), end), shortText(start.start(), end), e.getMessage());
        }
    }

    /** Skips the broken statement: to a ';' at depth 0, a closing '}' back at depth 0, or before an unmatched '}'. */
    private int recover(Token start) {
        resync(start.start());
        int depth = 0;
        int end = start.end();
        boolean consumed = false;
        while (true) {
            Token t = peek();
            if (t.kind() == Kind.EOF) {
                return end;
            }
            if ((t.is("}") || t.is(")") || t.is("]")) && depth == 0 && consumed) {
                return end;
            }
            next();
            consumed = true;
            end = t.end();
            if (t.is("{") || t.is("(") || t.is("[")) {
                depth++;
            } else if (t.is("}") || t.is(")") || t.is("]")) {
                depth = Math.max(0, depth - 1);
                if (depth == 0 && t.is("}") && !at("else") && !at(")") && !at(",") && !at(".") && !at(";")) {
                    return end;
                }
            } else if (t.is(";") && depth == 0) {
                return end;
            }
        }
    }

    private String shortText(int start, int end) {
        String s = lexer.source().substring(start, Math.min(end, lexer.source().length()));
        int nl = s.indexOf('\n');
        if (nl >= 0) {
            s = s.substring(0, nl);
        }
        s = s.trim().replaceAll("\\s+", " ");
        return s.length() > 80 ? s.substring(0, 77) + "..." : s;
    }

    private Stmt statementInner(Token start) {
        Token t = peek();
        if (t.kind() == Kind.ERROR) {
            throw error(t, "unexpected input");
        }
        if (t.is("{")) {
            return block();
        }
        if (t.is(";")) {
            consume();
            return new Empty(pos(start));
        }
        if (t.kind() == Kind.KEYWORD) {
            switch (t.text()) {
                case "import" -> {
                    consume();
                    StringBuilder path = new StringBuilder(word());
                    while (accept(".")) {
                        path.append('.').append(word());
                    }
                    String alias = path.substring(path.lastIndexOf(".") + 1);
                    if (accept("as")) {
                        alias = ident();
                    }
                    expectEnd();
                    return new Import(pos(start), path.toString(), alias);
                }
                case "var", "val" -> {
                    VarDecl d = varDecl();
                    expectEnd();
                    return new VarDecl(pos(start), d.isFinal(), d.name(), d.type(), d.init());
                }
                case "global", "static" -> {
                    if (peek(1).kind() == Kind.IDENT) {
                        consume();
                        String name = ident();
                        String type = accept("as") ? type() : null;
                        Expr init = null;
                        if (accept("=")) {
                            init = expression();
                        }
                        expectEnd();
                        if (init == null && t.text().equals("global")) {
                            throw new ParseError(t.line(), "a global needs a value");
                        }
                        return t.text().equals("global") ? new GlobalDecl(pos(start), name, type, init)
                                : new StaticDecl(pos(start), name, type, init);
                    }
                    throw error(peek(1), "expected a name after '" + t.text() + "'");
                }
                case "function" -> {
                    if (peek(1).kind() == Kind.IDENT) {
                        return function(start, false);
                    }
                }
                case "zenClass", "frigginClass" -> {
                    return zenClass(start);
                }
                case "if" -> {
                    consume();
                    Expr cond = expression();
                    Stmt then = statement();
                    Stmt otherwise = null;
                    if (accept("else")) {
                        otherwise = statement();
                    }
                    lastEnd = Math.max(lastEnd, (otherwise != null ? otherwise : then).pos().end());
                    return new If(pos(start), cond, then, otherwise);
                }
                case "for" -> {
                    consume();
                    List<String> names = new ArrayList<>();
                    names.add(ident());
                    while (accept(",")) {
                        names.add(ident());
                    }
                    expect("in");
                    Expr source = expression();
                    Stmt body = statement();
                    lastEnd = Math.max(lastEnd, body.pos().end());
                    return new For(pos(start), names, source, body);
                }
                case "while" -> {
                    consume();
                    Expr cond = expression();
                    Stmt body = statement();
                    lastEnd = Math.max(lastEnd, body.pos().end());
                    return new While(pos(start), cond, body);
                }
                case "return" -> {
                    consume();
                    Expr value = at(";") ? null : expression();
                    expectEnd();
                    return new Return(pos(start), value);
                }
                case "break" -> {
                    consume();
                    expectEnd();
                    return new Break(pos(start));
                }
                case "continue" -> {
                    consume();
                    expectEnd();
                    return new Continue(pos(start));
                }
                default -> {
                }
            }
        }
        Expr e = expression();
        expectEnd();
        return new ExprStmt(pos(start), e);
    }

    private void expectEnd() {
        Token t = peek();
        if (!t.is(";") && t.line() > lexer.lineOf(Math.max(0, lastEnd - 1))) {
            throw new ParseError(lexer.lineOf(Math.max(0, lastEnd - 1)), "expected ';' at the end of the line", true);
        }
        if (!t.is(";")) {
            throw error(t, "expected ';'");
        }
        consume();
    }

    private String word() {
        Token t = peek();
        if (!t.isWord()) {
            throw error(t, "expected a name");
        }
        return consume().text();
    }

    private Block block() {
        Token start = expect("{");
        lastEnd = start.end();
        List<Stmt> body = new ArrayList<>();
        while (!at("}")) {
            if (peek().kind() == Kind.EOF) {
                throw error(peek(), "expected '}'");
            }
            body.add(statement());
        }
        consume();
        return new Block(pos(start), body);
    }

    private VarDecl varDecl() {
        Token kw = consume();
        String name = ident();
        String type = accept("as") ? type() : null;
        Expr init = accept("=") ? expression() : null;
        return new VarDecl(pos(kw), kw.text().equals("val"), name, type, init);
    }

    private FuncDecl function(Token start, boolean isStatic) {
        expect("function");
        String name = ident();
        List<Param> params = params();
        String ret = accept("as") ? type() : null;
        Block body = block();
        return new FuncDecl(pos(start), isStatic, name, params, ret, body);
    }

    private List<Param> params() {
        expect("(");
        List<Param> params = new ArrayList<>();
        if (!at(")")) {
            do {
                String name = ident();
                String type = accept("as") ? type() : null;
                Expr def = accept("=") ? expression() : null;
                params.add(new Param(name, type, def));
            } while (accept(","));
        }
        expect(")");
        return params;
    }

    private Stmt zenClass(Token start) {
        consume();
        String name = ident();
        expect("{");
        List<VarDecl> fields = new ArrayList<>();
        List<StaticDecl> statics = new ArrayList<>();
        List<FuncDecl> methods = new ArrayList<>();
        List<FuncDecl> ctors = new ArrayList<>();
        while (!at("}")) {
            Token m = peek();
            if (m.kind() == Kind.EOF) {
                throw error(m, "expected '}'");
            }
            if (accept(";")) {
                continue;
            }
            if (m.is("static")) {
                if (peek(1).is("function")) {
                    consume();
                    methods.add(function(m, true));
                } else {
                    consume();
                    if (at("var") || at("val")) {
                        VarDecl d = varDecl();
                        statics.add(new StaticDecl(d.pos(), d.name(), d.type(), d.init()));
                    } else {
                        String n = ident();
                        String type = accept("as") ? type() : null;
                        Expr init = accept("=") ? expression() : null;
                        statics.add(new StaticDecl(pos(m), n, type, init));
                    }
                    expectEnd();
                }
            } else if (m.is("var") || m.is("val")) {
                VarDecl d = varDecl();
                expectEnd();
                fields.add(new VarDecl(pos(m), d.isFinal(), d.name(), d.type(), d.init()));
            } else if (m.is("function")) {
                methods.add(function(m, false));
            } else if (m.is("zenConstructor") || m.is("frigginConstructor")) {
                consume();
                List<Param> params = params();
                Block body = block();
                ctors.add(new FuncDecl(pos(m), false, "<init>", params, null, body));
            } else {
                throw error(m, "expected a field, method or zenConstructor in zenClass " + name);
            }
        }
        consume();
        statements += fields.size() + statics.size() + methods.size() + ctors.size();
        return new ClassDecl(pos(start), name, fields, statics, methods, ctors);
    }

    // ---- types ----

    /** A type as written, normalized without whitespace: {@code a.b.C}, {@code T[]}, {@code V[K]}, {@code [T]}, {@code function(A,B)R}. */
    private String type() {
        StringBuilder sb = new StringBuilder();
        if (at("function")) {
            consume();
            expect("(");
            sb.append("function(");
            if (!at(")")) {
                sb.append(type());
                while (accept(",")) {
                    sb.append(',').append(type());
                }
            }
            expect(")");
            sb.append(')').append(type());
            return sb.toString();
        }
        if (at("[")) {
            consume();
            sb.append('[').append(type()).append(']');
            expect("]");
        } else {
            sb.append(word());
            while (at(".") && peek(1).isWord()) {
                consume();
                sb.append('.').append(word());
            }
        }
        while (at("[")) {
            if (peek(1).is("]")) {
                consume();
                consume();
                sb.append("[]");
            } else if (peek(1).isWord() || peek(1).is("[")) {
                consume();
                String key = type();
                expect("]");
                sb.append('[').append(key).append(']');
            } else {
                break;
            }
        }
        return sb.toString();
    }

    // ---- expressions ----

    private Expr expression() {
        Token t = peek();
        Expr left = conditional();
        Token op = peek();
        if (op.kind() == Kind.OP && (op.text().equals("=") || op.text().length() == 2 && op.text().charAt(1) == '='
                && "+-*/%~|&^".indexOf(op.text().charAt(0)) >= 0)) {
            consume();
            Expr value = expression();
            return new Assign(t.line(), op.text(), left, value);
        }
        return left;
    }

    private Expr conditional() {
        Expr cond = orOr();
        if (at("?")) {
            Token q = consume();
            Expr then = conditional();
            expect(":");
            Expr otherwise = conditional();
            return new Ternary(q.line(), cond, then, otherwise);
        }
        return cond;
    }

    private Expr orOr() {
        Expr left = andAnd();
        while (at("||")) {
            Token op = consume();
            left = new Binary(op.line(), "||", left, andAnd());
        }
        return left;
    }

    private Expr andAnd() {
        Expr left = or();
        while (at("&&")) {
            Token op = consume();
            left = new Binary(op.line(), "&&", left, or());
        }
        return left;
    }

    private Expr or() {
        Expr left = xor();
        while (at("|")) {
            Token op = consume();
            left = new Binary(op.line(), "|", left, xor());
        }
        return left;
    }

    private Expr xor() {
        Expr left = and();
        while (at("^")) {
            Token op = consume();
            left = new Binary(op.line(), "^", left, and());
        }
        return left;
    }

    private Expr and() {
        Expr left = compare();
        while (at("&")) {
            Token op = consume();
            left = new Binary(op.line(), "&", left, compare());
        }
        return left;
    }

    private Expr compare() {
        Expr left = add();
        while (true) {
            Token t = peek();
            if (t.is("==") || t.is("!=") || t.is("<") || t.is(">") || t.is("<=") || t.is(">=") || t.is("in") || t.is("has")) {
                consume();
                left = new Binary(t.line(), t.text(), left, add());
            } else if (t.is("instanceof")) {
                consume();
                left = new InstanceOf(t.line(), left, type());
            } else {
                return left;
            }
        }
    }

    private Expr add() {
        Expr left = mul();
        while (at("+") || at("-") || at("~")) {
            Token op = consume();
            left = new Binary(op.line(), op.text(), left, mul());
        }
        return left;
    }

    private Expr mul() {
        Expr left = unary();
        while (at("*") || at("/") || at("%")) {
            Token op = consume();
            left = new Binary(op.line(), op.text(), left, unary());
        }
        return left;
    }

    private Expr unary() {
        if (at("!") || at("-")) {
            Token op = consume();
            return new Unary(op.line(), op.text(), unary());
        }
        if (at("+")) {
            consume();
            return unary();
        }
        return postfix();
    }

    private Expr postfix() {
        Expr base = primary();
        while (true) {
            Token t = peek();
            if (t.is(".")) {
                consume();
                Token name = peek();
                if (name.isWord() || name.kind() == Kind.STRING || name.kind() == Kind.NUMBER) {
                    consume();
                    base = new Member(t.line(), base, name.text());
                } else {
                    throw error(name, "expected a member name after '.'");
                }
            } else if (t.is("[")) {
                consume();
                Expr index = expression();
                expect("]");
                    base = new Index(t.line(), base, index);
            } else if (t.is("(")) {
                consume();
                List<Expr> args = new ArrayList<>();
                if (!at(")")) {
                    do {
                        if (at(")")) {
                            break; // trailing comma
                        }
                        args.add(expression());
                    } while (accept(","));
                }
                Token close = expect(")");
                lastEnd = close.end();
                base = new Call(t.line(), base, args);
            } else if (t.is("as")) {
                consume();
                base = new Cast(t.line(), base, type());
            } else if (t.is("..") || t.is("to")) {
                consume();
                return new Range(t.line(), base, expression());
            } else {
                return base;
            }
        }
    }

    private Expr primary() {
        Token t = peek();
        switch (t.kind()) {
            case NUMBER, FLOAT -> {
                consume();
                return new Num(t.line(), t.text(), t.kind() == Kind.FLOAT);
            }
            case STRING -> {
                consume();
                return new Str(t.line(), t.text());
            }
            case IDENT -> {
                consume();
                return new Name(t.line(), t.text());
            }
            case KEYWORD -> {
                switch (t.text()) {
                    case "true", "false" -> {
                        consume();
                        return new Bool(t.line(), t.text().equals("true"));
                    }
                    case "null" -> {
                        consume();
                        return new Null(t.line());
                    }
                    case "this" -> {
                        consume();
                        return new This(t.line());
                    }
                    case "function" -> {
                        consume();
                        List<Param> params = params();
                        if (accept("as")) {
                            type();
                        }
                        Block body = block();
                        return new Lambda(t.line(), params, body);
                    }
                    default -> throw error(t, "expected an expression");
                }
            }
            case OP -> {
                switch (t.text()) {
                    case "(" -> {
                        consume();
                        Expr e = expression();
                        lastEnd = expect(")").end();
                        return e;
                    }
                    case "[" -> {
                        consume();
                        List<Expr> items = new ArrayList<>();
                        while (!at("]")) {
                            items.add(expression());
                            if (!accept(",")) {
                                break;
                            }
                        }
                        lastEnd = expect("]").end();
                        return new ArrayLit(t.line(), items);
                    }
                    case "{" -> {
                        consume();
                        List<Expr> keys = new ArrayList<>();
                        List<Expr> values = new ArrayList<>();
                        while (!at("}")) {
                            Token k = peek();
                            if (k.isWord() && peek(1).is(":")) {
                                consume();
                                keys.add(new Str(k.line(), k.text()));
                            } else {
                                keys.add(conditional());
                            }
                            expect(":");
                            values.add(expression());
                            if (!accept(",")) {
                                break;
                            }
                        }
                        lastEnd = expect("}").end();
                        return new MapLit(t.line(), keys, values);
                    }
                    case "<" -> {
                        String[] raw = lexer.scanBracket(t.end());
                        if (raw == null || raw[0].isEmpty()) {
                            throw new ParseError(t.line(), "malformed bracket handler");
                        }
                        int end = Integer.parseInt(raw[1]);
                        resync(end);
                        lastEnd = end;
                        return new Bracket(t.line(), raw[0]);
                    }
                    default -> throw error(t, "expected an expression");
                }
            }
            default -> throw error(t, "expected an expression");
        }
    }
}
