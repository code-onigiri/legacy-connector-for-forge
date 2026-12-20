package dev.modding.legacyconnector.compat.kubejs.zen;

import java.util.List;

/** Syntax tree of a ZenScript file (MineTweaker 3 / CraftTweaker 4 dialect), as read by {@link ZenParser}. */
final class ZenAst {
    private ZenAst() {
    }

    /** Source position of a statement: first line and the character span it covers. */
    record Pos(int line, int start, int end) {
    }

    // ---- expressions ----

    sealed interface Expr permits Num, Str, Bool, Null, Bracket, Name, This, Member, Index, Call, Binary, Unary, Ternary,
            Cast, InstanceOf, ArrayLit, MapLit, Lambda, Assign, Range {
        int line();
    }

    /**
     * A number literal; {@code js} is the JavaScript text (suffixes stripped), {@code isFloat} a float/double literal
     * ({@code 2.0}, {@code 1e3}, {@code 5f}, {@code 2d}).
     */
    record Num(int line, String js, boolean isFloat) implements Expr {
    }

    record Str(int line, String value) implements Expr {
    }

    record Bool(int line, boolean value) implements Expr {
    }

    record Null(int line) implements Expr {
    }

    /** {@code <raw>}: the inner text without whitespace. */
    record Bracket(int line, String raw) implements Expr {
    }

    record Name(int line, String name) implements Expr {
    }

    record This(int line) implements Expr {
    }

    record Member(int line, Expr target, String name) implements Expr {
    }

    record Index(int line, Expr target, Expr index) implements Expr {
    }

    record Call(int line, Expr callee, List<Expr> args) implements Expr {
    }

    /** Binary operator, including {@code && ||} and the comparisons. */
    record Binary(int line, String op, Expr left, Expr right) implements Expr {
    }

    /** Unary {@code !} or {@code -}. */
    record Unary(int line, String op, Expr operand) implements Expr {
    }

    record Ternary(int line, Expr cond, Expr then, Expr otherwise) implements Expr {
    }

    record Cast(int line, Expr value, String type) implements Expr {
    }

    record InstanceOf(int line, Expr value, String type) implements Expr {
    }

    record ArrayLit(int line, List<Expr> items) implements Expr {
    }

    record MapLit(int line, List<Expr> keys, List<Expr> values) implements Expr {
    }

    record Lambda(int line, List<Param> params, Block body) implements Expr {
    }

    /** {@code target op value} with op one of {@code = += -= *= /= %= ~= |= &= ^=}. */
    record Assign(int line, String op, Expr target, Expr value) implements Expr {
    }

    /** {@code from .. to} or {@code from to to}. */
    record Range(int line, Expr from, Expr to) implements Expr {
    }

    record Param(String name, String type, Expr defaultValue) {
    }

    // ---- statements ----

    sealed interface Stmt permits ExprStmt, VarDecl, If, For, While, Return, Break, Continue, Block, FuncDecl, Import, GlobalDecl,
            StaticDecl, ClassDecl, Bad, Empty {
        Pos pos();
    }

    record ExprStmt(Pos pos, Expr expr) implements Stmt {
    }

    /** {@code var}/{@code val} (also a zenClass field when {@code isStatic} is false and it sits in a class). */
    record VarDecl(Pos pos, boolean isFinal, String name, String type, Expr init) implements Stmt {
    }

    record If(Pos pos, Expr cond, Stmt then, Stmt otherwise) implements Stmt {
    }

    record For(Pos pos, List<String> names, Expr source, Stmt body) implements Stmt {
    }

    record While(Pos pos, Expr cond, Stmt body) implements Stmt {
    }

    record Return(Pos pos, Expr value) implements Stmt {
    }

    record Break(Pos pos) implements Stmt {
    }

    record Continue(Pos pos) implements Stmt {
    }

    record Block(Pos pos, List<Stmt> body) implements Stmt {
    }

    record FuncDecl(Pos pos, boolean isStatic, String name, List<Param> params, String returnType, Block body) implements Stmt {
    }

    record Import(Pos pos, String path, String alias) implements Stmt {
    }

    record GlobalDecl(Pos pos, String name, String type, Expr init) implements Stmt {
    }

    record StaticDecl(Pos pos, String name, String type, Expr init) implements Stmt {
    }

    /**
     * {@code zenClass}: instance fields, static fields, instance and static methods, constructors (in source order within
     * each list).
     */
    record ClassDecl(Pos pos, String name, List<VarDecl> fields, List<StaticDecl> statics, List<FuncDecl> methods,
                     List<FuncDecl> constructors) implements Stmt {
    }

    /** A statement that did not parse; the parser already reported it. */
    record Bad(Pos pos, String text, String message) implements Stmt {
    }

    record Empty(Pos pos) implements Stmt {
    }

    /** A parsed file with its preprocessor lines. */
    record File(List<Stmt> body, List<Preprocessor> preprocessors, int statementCount) {
    }

    record Preprocessor(int line, String name, List<String> args) {
    }
}
