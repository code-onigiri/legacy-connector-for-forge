package dev.modding.legacyconnector.compat.kubejs.zen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

import dev.modding.legacyconnector.compat.kubejs.zen.ZenAst.*;

/**
 * Writes the JavaScript for a parsed ZenScript file, following the output contract of {@link ZenTranslator}: every value
 * operation goes through the runtime object {@code Z}, only local control flow, local variables and local functions stay
 * native JavaScript. Emits only the syntax KubeJS's Rhino accepts (no class, destructuring, spread, default parameters).
 */
final class ZenEmitter {

    private static final String IND = "  ";

    /** JavaScript reserved words and names the emitted code itself relies on; a ZenScript name equal to one gets a '_' suffix. */
    private static final Set<String> RESERVED = Set.of("break", "case", "catch", "class", "const", "continue", "debugger",
            "default", "delete", "do", "else", "enum", "export", "extends", "false", "finally", "for", "function", "if", "import",
            "in", "instanceof", "new", "null", "return", "super", "switch", "this", "throw", "true", "try", "typeof", "var",
            "void", "while", "with", "yield", "let", "static", "implements", "interface", "package", "private", "protected",
            "public", "await", "abstract", "boolean", "byte", "char", "double", "final", "float", "goto", "int", "long", "native",
            "short", "synchronized", "throws", "transient", "volatile", "arguments", "eval", "undefined", "NaN", "Infinity",
            "Object", "Z", "LegacyZen");

    private static final Set<String> NUMERIC_TYPES = Set.of("byte", "short", "int", "long", "float", "double");
    private static final Pattern JS_IDENT = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");

    private enum Kind { VAR, FUNC, CLASS, FIELD, METHOD, SFIELD, SMETHOD, GLOBAL }

    /** {@code loopLocal}: declared inside a loop of the current function (see {@link #capture}). */
    private record Sym(Kind kind, String js, ClassInfo owner, boolean loopLocal) {
        Sym(Kind kind, String js, ClassInfo owner) {
            this(kind, js, owner, false);
        }
    }

    /** A lambda being emitted: its own scope and the loop-local variables of enclosing scopes it reads. */
    private record Capture(Scope scope, Set<String> names) {
    }

    private static final class ClassInfo {
        final String name;
        final String js;
        final Set<String> staticFields = new HashSet<>();
        final Set<String> staticMethods = new HashSet<>();

        ClassInfo(String name, String js) {
            this.name = name;
            this.js = js;
        }
    }

    private static final class Scope {
        final Scope parent;
        final Map<String, Sym> syms = new HashMap<>();
        /** Names declared in the JavaScript block this scope stands for. */
        final Set<String> js = new HashSet<>();
        /** Set on method, constructor and field-initializer scopes of a zenClass: {@code this} is {@code __this}. */
        boolean hasThis;
        /** Inside a loop of the current function. */
        boolean inLoop;

        Scope(Scope parent) {
            this.parent = parent;
            this.inLoop = parent != null && parent.inLoop;
        }

        Scope(Scope parent, boolean loop) {
            this(parent);
            this.inLoop |= loop;
        }

        /** The scope that declares {@code name} as seen from here. */
        Scope owner(String name) {
            for (Scope s = this; s != null; s = s.parent) {
                if (s.syms.containsKey(name)) {
                    return s;
                }
            }
            return null;
        }

        boolean within(Scope ancestor) {
            for (Scope s = this; s != null; s = s.parent) {
                if (s == ancestor) {
                    return true;
                }
            }
            return false;
        }

        Sym lookup(String name) {
            for (Scope s = this; s != null; s = s.parent) {
                Sym sym = s.syms.get(name);
                if (sym != null) {
                    return sym;
                }
            }
            return null;
        }

        boolean inMethod() {
            for (Scope s = this; s != null; s = s.parent) {
                if (s.hasThis) {
                    return true;
                }
            }
            return false;
        }
    }

    /** A construct the emitter cannot express; the enclosing statement becomes a {@code Z.unsupported} call. */
    private static final class Unsupported extends RuntimeException {
        final int line;

        Unsupported(int line, String message) {
            super(message, null, false, false);
            this.line = line;
        }
    }

    private final String source;
    private final String version;
    private final String relPath;
    private final List<ZenTranslator.Diagnostic> diagnostics;
    private int temp;
    private final java.util.ArrayDeque<Capture> captures = new java.util.ArrayDeque<>();

    ZenEmitter(String source, String version, String relPath, List<ZenTranslator.Diagnostic> diagnostics) {
        this.source = source;
        this.version = version;
        this.relPath = relPath;
        this.diagnostics = diagnostics;
    }

    // ---- file ----

    String emit(ZenAst.File file) {
        Integer priority = null;
        String loader = null;
        List<String> modloaded = new ArrayList<>();
        boolean norun = false;
        boolean ignoreBracketErrors = false;
        for (Preprocessor p : file.preprocessors()) {
            switch (p.name()) {
                case "priority" -> {
                    if (p.args().size() != 1 || !p.args().get(0).matches("[+-]?\\d+")) {
                        diag(p.line(), "preprocessor: #priority needs one whole number");
                    } else if (priority == null) {
                        priority = Integer.parseInt(p.args().get(0).replace("+", ""));
                    }
                }
                case "loader" -> {
                    if (p.args().isEmpty()) {
                        diag(p.line(), "preprocessor: #loader needs a loader name");
                    } else if (loader == null) {
                        loader = String.join(" ", p.args());
                    }
                }
                case "modloaded" -> modloaded.addAll(p.args());
                case "norun" -> norun = true;
                case "ignoreBracketErrors" -> ignoreBracketErrors = true;
                case "debug", "profile" -> {
                    // logging switches of CraftTweaker's own compiler; nothing to translate
                }
                default -> diag(p.line(), "preprocessor: #" + p.name() + " is not supported");
            }
        }

        StringBuilder out = new StringBuilder();
        out.append("// legacy-scripts/").append(version).append('/').append(relPath).append(", translated by Legacy Connector\n");
        if (norun) {
            out.append("LegacyZen.skipped(").append(str(version)).append(", ").append(str(relPath)).append(");\n");
            return out.toString();
        }
        out.append("LegacyZen.script(").append(str(version)).append(", ").append(str(relPath)).append(", ")
                .append(priority == null ? 0 : priority).append(", ").append(loader == null ? "null" : str(loader)).append(", [");
        for (int i = 0; i < modloaded.size(); i++) {
            out.append(i > 0 ? ", " : "").append(str(modloaded.get(i)));
        }
        out.append("], function (Z) {\n");
        out.append(body(file.body()));
        out.append('}').append(ignoreBracketErrors ? ", true" : "").append(");\n");
        return out.toString();
    }

    private String body(List<Stmt> body) {
        Scope root = new Scope(null);
        StringBuilder out = new StringBuilder();
        // Hoisted, in this order: imports, zenClasses, function exports, statics and globals; then the script in order.
        Map<String, List<FuncDecl>> functions = new LinkedHashMap<>();
        for (Stmt s : body) {
            if (s instanceof Import im) {
                Sym existing = root.syms.get(im.alias());
                if (existing != null) {
                    diag(im.pos().line(), "unsupported: import of " + im.alias() + " clashes with an earlier declaration");
                    out.append(IND).append(unsupportedCall(im.pos(), im.pos().line())).append(";\n");
                    continue;
                }
                String js = declare(root, im.alias(), Kind.VAR, null);
                out.append(IND).append("const ").append(js).append(" = Z.import(").append(str(im.path())).append(");\n");
            }
        }
        for (Stmt s : body) {
            if (s instanceof ClassDecl c) {
                String js = declare(root, c.name(), Kind.CLASS, null);
                ClassInfo ci = new ClassInfo(c.name(), js);
                root.syms.put(c.name(), new Sym(Kind.CLASS, js, ci));
            } else if (s instanceof FuncDecl f) {
                functions.computeIfAbsent(f.name(), k -> new ArrayList<>()).add(f);
            } else if (s instanceof StaticDecl st) {
                declare(root, st.name(), Kind.VAR, null);
            } else if (s instanceof GlobalDecl g) {
                root.syms.put(g.name(), new Sym(Kind.GLOBAL, null, null));
            }
        }
        for (String name : functions.keySet()) {
            if (root.syms.containsKey(name)) {
                diag(functions.get(name).get(0).pos().line(), "unsupported: function " + name + " clashes with an earlier declaration");
                continue;
            }
            String js = declare(root, name, Kind.FUNC, null);
            if (functions.get(name).size() > 1) {
                for (int i = 1; i <= functions.get(name).size(); i++) {
                    root.js.add(js + "$" + i);
                }
            }
        }
        for (Stmt s : body) {
            if (s instanceof ClassDecl c) {
                statementSafe(s, root, 1, out, () -> classDecl(c, root, 1));
            }
        }
        for (String name : functions.keySet()) {
            Sym sym = root.syms.get(name);
            if (sym != null && sym.kind() == Kind.FUNC) {
                out.append(IND).append("Z.setStatic(").append(str(relPath)).append(", ").append(str(name)).append(", ")
                        .append(sym.js()).append(");\n");
            }
        }
        for (Stmt s : body) {
            if (s instanceof StaticDecl st) {
                statementSafe(s, root, 1, out, () -> {
                    String js = root.syms.get(st.name()).js();
                    return IND + "let " + js + " = " + initValue(st.type(), st.init(), root, 1) + ";\n" + IND + "Z.setStatic("
                            + str(relPath) + ", " + str(st.name()) + ", " + js + ");\n";
                });
            } else if (s instanceof GlobalDecl g) {
                statementSafe(s, root, 1, out, () -> IND + "Z.setGlobal(" + str(g.name()) + ", "
                        + initValue(g.type(), g.init(), root, 1) + ");\n");
            }
        }
        Set<String> dispatched = new HashSet<>();
        for (Stmt s : body) {
            if (s instanceof Import || s instanceof ClassDecl || s instanceof StaticDecl || s instanceof GlobalDecl) {
                continue;
            }
            if (s instanceof FuncDecl f) {
                Sym sym = root.syms.get(f.name());
                List<FuncDecl> group = functions.get(f.name());
                if (sym == null || sym.kind() != Kind.FUNC) {
                    out.append(IND).append(unsupportedCall(f.pos(), f.pos().line())).append(";\n");
                    continue;
                }
                if (group.size() == 1) {
                    statementSafe(s, root, 1, out, () -> IND + function("function " + sym.js(), f.params(), f.body(), root, 1, false)
                            + "\n");
                } else {
                    int index = group.indexOf(f) + 1;
                    statementSafe(s, root, 1, out, () -> IND + function("function " + sym.js() + "$" + index, f.params(), f.body(),
                            root, 1, false) + "\n");
                    if (dispatched.add(f.name())) {
                        out.append(IND).append("function ").append(sym.js()).append("() {\n")
                                .append(dispatch(group, f.name(), i -> sym.js() + "$" + i, "null", true, 2)).append(IND).append("}\n");
                    }
                }
                continue;
            }
            statement(s, root, 1, out);
        }
        return out.toString();
    }

    // ---- zenClass ----

    private String classDecl(ClassDecl c, Scope root, int ind) {
        ClassInfo ci = root.syms.get(c.name()).owner();
        String cls = ci.js;
        Scope classScope = new Scope(root);
        for (VarDecl f : c.fields()) {
            classScope.syms.put(f.name(), new Sym(Kind.FIELD, f.name(), ci));
        }
        for (FuncDecl m : c.methods()) {
            if (m.isStatic()) {
                ci.staticMethods.add(m.name());
                classScope.syms.put(m.name(), new Sym(Kind.SMETHOD, m.name(), ci));
            } else {
                classScope.syms.put(m.name(), new Sym(Kind.METHOD, m.name(), ci));
            }
        }
        for (StaticDecl s : c.statics()) {
            ci.staticFields.add(s.name());
            classScope.syms.put(s.name(), new Sym(Kind.SFIELD, s.name(), ci));
        }
        String in = IND.repeat(ind);
        String in1 = IND.repeat(ind + 1);
        StringBuilder out = new StringBuilder();
        out.append("function ").append(cls).append("() {\n");
        out.append(in1).append("const __this = Object.create(").append(cls).append(".prototype);\n");
        Scope init = new Scope(classScope);
        init.hasThis = true;
        for (VarDecl f : c.fields()) {
            out.append(in1).append("__this").append(prop(f.name())).append(" = ").append(initValue(f.type(), f.init(), init, ind + 1))
                    .append(";\n");
        }
        List<FuncDecl> ctors = c.constructors();
        if (ctors.size() == 1) {
            out.append(in1).append(cls).append(".__new.apply(__this, arguments);\n");
        } else if (ctors.size() > 1) {
            out.append(dispatch(ctors, "zenConstructor of " + c.name(), i -> cls + ".__new$" + i, "__this", false, ind + 1));
        }
        out.append(in1).append("return __this;\n").append(in).append("}\n");
        for (int i = 0; i < ctors.size(); i++) {
            String target = cls + ".__new" + (ctors.size() > 1 ? "$" + (i + 1) : "");
            out.append(in).append(target).append(" = ").append(function("function ", ctors.get(i).params(), ctors.get(i).body(),
                    classScope, ind, true)).append(";\n");
        }
        Map<String, List<FuncDecl>> groups = new LinkedHashMap<>();
        for (FuncDecl m : c.methods()) {
            groups.computeIfAbsent((m.isStatic() ? "static " : "") + m.name(), k -> new ArrayList<>()).add(m);
        }
        for (List<FuncDecl> group : groups.values()) {
            FuncDecl first = group.get(0);
            String owner = first.isStatic() ? cls : cls + ".prototype";
            if (group.size() == 1) {
                out.append(in).append(owner).append(prop(first.name())).append(" = ").append(function("function ", first.params(),
                        first.body(), classScope, ind, !first.isStatic())).append(";\n");
            } else {
                for (int i = 0; i < group.size(); i++) {
                    FuncDecl m = group.get(i);
                    out.append(in).append(owner).append(prop(m.name() + "$" + (i + 1))).append(" = ").append(function("function ",
                            m.params(), m.body(), classScope, ind, !m.isStatic())).append(";\n");
                }
                out.append(in).append(owner).append(prop(first.name())).append(" = function () {\n")
                        .append(dispatch(group, c.name() + "." + first.name(), i -> "this" + prop(first.name() + "$" + i), "this",
                                true, ind + 1))
                        .append(in).append("};\n");
            }
        }
        for (StaticDecl s : c.statics()) {
            out.append(in).append(cls).append(prop(s.name())).append(" = ").append(initValue(s.type(), s.init(), classScope, ind))
                    .append(";\n");
        }
        out.append(in).append("Z.setStatic(").append(str(relPath)).append(", ").append(str(c.name())).append(", ").append(cls)
                .append(");\n");
        return in + out;
    }

    /**
     * The body of an overload dispatcher: a switch on {@code arguments.length}; overloads that take the same number of
     * arguments are told apart by their declared parameter types ({@code Z.op("instanceof", arg, type)}), the last one of
     * them is the fallback. {@code target} maps a 1-based overload index to the function to apply.
     */
    private String dispatch(List<FuncDecl> group, String what, IntFunction<String> target, String self, boolean returns, int ind) {
        Map<Integer, List<Integer>> byCount = new TreeMap<>();
        for (int i = 0; i < group.size(); i++) {
            List<Param> params = group.get(i).params();
            int required = 0;
            for (Param p : params) {
                if (p.defaultValue() == null) {
                    required++;
                }
            }
            for (int n = required; n <= params.size(); n++) {
                byCount.computeIfAbsent(n, k -> new ArrayList<>()).add(i);
            }
        }
        String in = IND.repeat(ind);
        String in1 = in + IND;
        String in2 = in1 + IND;
        StringBuilder out = new StringBuilder(in).append("switch (arguments.length) {\n");
        for (Map.Entry<Integer, List<Integer>> e : byCount.entrySet()) {
            int n = e.getKey();
            List<Integer> candidates = e.getValue();
            if (candidates.size() == 1) {
                out.append(in1).append("case ").append(n).append(": ").append(apply(target, candidates.get(0), self, returns)).append('\n');
                continue;
            }
            out.append(in1).append("case ").append(n).append(":\n");
            Set<String> seen = new HashSet<>();
            for (int k = 0; k < candidates.size(); k++) {
                int i = candidates.get(k);
                List<Param> params = group.get(i).params();
                List<String> tests = new ArrayList<>();
                for (int j = 0; j < n; j++) {
                    String type = params.get(j).type();
                    if (type != null) {
                        tests.add("Z.truthy(Z.op(\"instanceof\", arguments[" + j + "], " + str(type) + "))");
                    }
                }
                String test = String.join(" && ", tests);
                boolean last = k == candidates.size() - 1;
                if (!last && test.isEmpty() || !seen.add(test)) {
                    diag(group.get(i).pos().line(), "unsupported: overloads of " + what + " with " + n
                            + " arguments that the parameter types cannot tell apart");
                }
                if (last) {
                    out.append(in2).append(apply(target, i, self, returns)).append('\n');
                } else {
                    out.append(in2).append("if (").append(test.isEmpty() ? "true" : test).append(") { ")
                            .append(apply(target, i, self, returns)).append(" }\n");
                }
            }
        }
        out.append(in1).append("default: ").append(returns ? "return " : "").append("Z.unsupported(")
                .append(str("no overload of " + what + " takes this many arguments")).append(", ").append(group.get(0).pos().line())
                .append(");\n");
        out.append(in).append("}\n");
        return out.toString();
    }

    private static String apply(IntFunction<String> target, int index, String self, boolean returns) {
        String call = target.apply(index + 1) + ".apply(" + self + ", arguments);";
        return returns ? "return " + call : call + " break;";
    }

    // ---- functions ----

    /** {@code header(params) { body }} with the closing brace at {@code ind}; no trailing newline. */
    private String function(String header, List<Param> params, Block body, Scope parent, int ind, boolean method) {
        Scope fs = new Scope(parent);
        fs.inLoop = false;
        fs.hasThis = method;
        if (method) {
            fs.js.add("__this");
        }
        List<String> names = new ArrayList<>();
        StringBuilder defaults = new StringBuilder();
        String in1 = IND.repeat(ind + 1);
        for (Param p : params) {
            names.add(declare(fs, p.name(), Kind.VAR, null));
        }
        for (int i = 0; i < params.size(); i++) {
            Param p = params.get(i);
            if (p.defaultValue() != null) {
                defaults.append(in1).append("if (").append(names.get(i)).append(" === undefined) ").append(names.get(i)).append(" = ")
                        .append(expr(p.defaultValue(), fs, ind + 1)).append(";\n");
            }
        }
        StringBuilder out = new StringBuilder();
        out.append(header).append('(').append(String.join(", ", names)).append(") {\n");
        if (method) {
            out.append(in1).append("const __this = this;\n");
        }
        out.append(defaults);
        for (Stmt s : body.body()) {
            statement(s, fs, ind + 1, out);
        }
        out.append(IND.repeat(ind)).append('}');
        return out.toString();
    }

    // ---- statements ----

    private interface Text {
        String get();
    }

    /** Runs {@code text}; if it hits something the translation cannot express the statement becomes {@code Z.unsupported}. */
    private void statementSafe(Stmt s, Scope sc, int ind, StringBuilder out, Text text) {
        int mark = diagnostics.size();
        int tempMark = temp;
        try {
            out.append(text.get());
        } catch (Unsupported u) {
            while (diagnostics.size() > mark) {
                diagnostics.remove(diagnostics.size() - 1);
            }
            temp = tempMark;
            diag(u.line, "unsupported: " + u.getMessage());
            String call = unsupportedCall(s.pos(), u.line);
            if (s instanceof VarDecl v) {
                // keep the name declared so later statements still link; its value is whatever Z.unsupported returns
                String js = declare(sc, v.name(), Kind.VAR, null);
                out.append(IND.repeat(ind)).append("let ").append(js).append(" = ").append(call).append(";\n");
            } else if (s instanceof StaticDecl st && sc.syms.get(st.name()) != null && sc.syms.get(st.name()).kind() == Kind.VAR) {
                // the file-level alias was declared up front; keep it defined
                out.append(IND.repeat(ind)).append("let ").append(sc.syms.get(st.name()).js()).append(" = ").append(call).append(";\n");
            } else {
                out.append(IND.repeat(ind)).append(call).append(";\n");
            }
        }
    }

    private void statement(Stmt s, Scope sc, int ind, StringBuilder out) {
        if (s instanceof Bad bad) {
            out.append(IND.repeat(ind)).append("Z.unsupported(").append(str(bad.text())).append(", ").append(bad.pos().line())
                    .append(");\n");
            return;
        }
        if (s instanceof Empty) {
            return;
        }
        statementSafe(s, sc, ind, out, () -> statementText(s, sc, ind));
    }

    private String statementText(Stmt s, Scope sc, int ind) {
        String in = IND.repeat(ind);
        if (s instanceof ExprStmt e) return in + (e.expr() instanceof Assign a ? assign(a, sc, ind) : expr(e.expr(), sc, ind)) + ";\n";
        if (s instanceof VarDecl v) {
            String init = initValue(v.type(), v.init(), sc, ind);
            String js = declare(sc, v.name(), Kind.VAR, init);
            return in + "let " + js + " = " + init + ";\n";
        }
        if (s instanceof If i) return in + ifText(i, sc, ind) + "\n";
        if (s instanceof For f) return forText(f, sc, ind);
        if (s instanceof While w) return in + "while (" + cond(w.cond(), sc, ind) + ") {\n" + blockBody(w.body(), new Scope(sc, true), ind + 1) + in + "}\n";
        if (s instanceof Return r) return in + (r.value() == null ? "return;" : "return " + expr(r.value(), sc, ind) + ";") + "\n";
        if (s instanceof Break) return in + "break;\n";
        if (s instanceof Continue) return in + "continue;\n";
        if (s instanceof Block b) return in + "{\n" + blockBody(b, new Scope(sc), ind + 1) + in + "}\n";
        if (s instanceof FuncDecl f) {
            String js = declare(sc, f.name(), Kind.FUNC, null);
            return in + function("function " + js, f.params(), f.body(), sc, ind, false) + "\n";
        }
        if (s instanceof Import im) throw new Unsupported(im.pos().line(), "import inside a block");
        if (s instanceof GlobalDecl g) throw new Unsupported(g.pos().line(), "global declared inside a block");
        if (s instanceof StaticDecl st) throw new Unsupported(st.pos().line(), "static declared inside a block");
        if (s instanceof ClassDecl c) throw new Unsupported(c.pos().line(), "zenClass declared inside a block");
        if (s instanceof Bad) throw new IllegalStateException();
        if (s instanceof Empty) return "";
        throw new IllegalStateException("Unexpected statement: " + s);
    }

    private String ifText(If i, Scope sc, int ind) {
        String in = IND.repeat(ind);
        StringBuilder out = new StringBuilder();
        out.append("if (").append(cond(i.cond(), sc, ind)).append(") {\n").append(blockBody(i.then(), new Scope(sc), ind + 1))
                .append(in).append('}');
        if (i.otherwise() instanceof If elseIf) {
            out.append(" else ").append(ifText(elseIf, sc, ind));
        } else if (i.otherwise() != null) {
            out.append(" else {\n").append(blockBody(i.otherwise(), new Scope(sc), ind + 1)).append(in).append('}');
        }
        return out.toString();
    }

    /** The statements of a block (or a single statement) inside an already opened JavaScript block. */
    private String blockBody(Stmt body, Scope scope, int ind) {
        StringBuilder out = new StringBuilder();
        if (body instanceof Block b) {
            for (Stmt s : b.body()) {
                statement(s, scope, ind, out);
            }
        } else {
            statement(body, scope, ind, out);
        }
        return out.toString();
    }

    private String forText(For f, Scope sc, int ind) {
        String in = IND.repeat(ind);
        int line = f.pos().line();
        if (f.names().size() > 2) {
            throw new Unsupported(line, "for loop with more than two variables");
        }
        if (f.source() instanceof Range r) {
            if (f.names().size() != 1) {
                throw new Unsupported(line, "for loop with two variables over a number range");
            }
            String from = expr(r.from(), sc, ind);
            String to = expr(r.to(), sc, ind);
            Scope loop = new Scope(sc, true);
            String v = declare(loop, f.names().get(0), Kind.VAR, null);
            StringBuilder out = new StringBuilder(in).append("for (let ").append(v).append(" = ").append(from);
            if (isSimple(r.to())) {
                out.append("; ").append(v).append(" < ").append(to);
            } else {
                String end = "__end" + (++temp);
                out.append(", ").append(end).append(" = ").append(to).append("; ").append(v).append(" < ").append(end);
            }
            out.append("; ").append(v).append("++) {\n").append(blockBody(f.body(), new Scope(loop), ind + 1)).append(in).append("}\n");
            return out.toString();
        }
        String source = expr(f.source(), sc, ind);
        if (f.names().size() == 1) {
            Scope loop = new Scope(sc, true);
            String v = declare(loop, f.names().get(0), Kind.VAR, null);
            return in + "for (const " + v + " of Z.iter(" + source + ")) {\n" + blockBody(f.body(), new Scope(loop), ind + 1) + in + "}\n";
        }
        String entry = "__e" + (++temp);
        Scope body = new Scope(sc, true);
        String k = declare(body, f.names().get(0), Kind.VAR, null);
        String v = declare(body, f.names().get(1), Kind.VAR, null);
        String in1 = IND.repeat(ind + 1);
        // 'let', not 'const': Rhino keeps the first value of a 'const' declared inside a loop body on later iterations
        return in + "for (const " + entry + " of Z.entries(" + source + ")) {\n" + in1 + "let " + k + " = " + entry + "[0];\n" + in1
                + "let " + v + " = " + entry + "[1];\n" + blockBody(f.body(), body, ind + 1) + in + "}\n";
    }

    private static boolean isSimple(Expr e) {
        return e instanceof Num || e instanceof Name;
    }

    /** A declaration's value: the initializer converted to the declared type, or the type's default value. */
    private String initValue(String type, Expr init, Scope sc, int ind) {
        if (init == null) {
            if (type == null) {
                return "null";
            }
            return NUMERIC_TYPES.contains(type) ? "0" : type.equals("bool") ? "false" : "null";
        }
        String value = expr(init, sc, ind);
        Sym typeSym = type == null ? null : sc.lookup(type);
        if (type == null || type.startsWith("function(") || init instanceof Null
                || init instanceof Cast c && c.type().equals(type)
                || typeSym != null && typeSym.kind() == Kind.CLASS // a zenClass of this file: instances are plain objects
                || init instanceof Bool && type.equals("bool")
                || init instanceof Str && type.equals("string")
                || init instanceof Num n && n.js().matches("\\d+") && Set.of("int", "long", "short", "byte").contains(type)) {
            return value;
        }
        return "Z.cast(" + value + ", " + str(type) + ")";
    }

    // ---- expressions ----

    private String expr(Expr e, Scope sc, int ind) {
        if (e instanceof Num n) return number(n);
        if (e instanceof Str s) return str(s.value());
        if (e instanceof Bool b) return b.value() ? "true" : "false";
        if (e instanceof Null) return "null";
        if (e instanceof Bracket b) return "Z.bracket(" + str(b.raw()) + ")";
        if (e instanceof Name n) return nameRead(n, sc);
        if (e instanceof This) return thisRef(sc);
        if (e instanceof Member m) return memberRead(m, sc, ind);
        if (e instanceof Index i) return "Z.index(" + expr(i.target(), sc, ind) + ", " + expr(i.index(), sc, ind) + ")";
        if (e instanceof Call c) return call(c, sc, ind);
        if (e instanceof Binary b) return b.op().equals("&&") || b.op().equals("||")
                ? "(" + cond(b.left(), sc, ind) + " " + b.op() + " " + cond(b.right(), sc, ind) + ")"
                : "Z.op(" + str(b.op()) + ", " + expr(b.left(), sc, ind) + ", " + expr(b.right(), sc, ind) + ")";
        if (e instanceof Unary u) return u.op().equals("!") ? "!" + cond(u.operand(), sc, ind)
                : u.operand() instanceof Num n && !isMarkedFloat(n) ? "-" + n.js()
                : u.operand() instanceof Num n ? "Z.float(-" + n.js() + ")" : "Z.op1(" + str(u.op()) + ", " + expr(u.operand(), sc, ind) + ")";
        if (e instanceof Ternary t) return "(" + cond(t.cond(), sc, ind) + " ? " + expr(t.then(), sc, ind) + " : " + expr(t.otherwise(), sc, ind) + ")";
        if (e instanceof Cast c) return "Z.cast(" + expr(c.value(), sc, ind) + ", " + str(c.type()) + ")";
        if (e instanceof InstanceOf i) return "Z.op(\"instanceof\", " + expr(i.value(), sc, ind) + ", " + str(i.type()) + ")";
        if (e instanceof ArrayLit a) return "[" + list(a.items(), sc, ind) + "]";
        if (e instanceof MapLit m) {
            StringBuilder out = new StringBuilder("Z.map([");
            for (int i = 0; i < m.keys().size(); i++) {
                out.append(i > 0 ? ", " : "").append('[').append(expr(m.keys().get(i), sc, ind)).append(", ")
                        .append(expr(m.values().get(i), sc, ind)).append(']');
            }
            return out.append("])").toString();
        }
        if (e instanceof Lambda l) return lambda(l, sc, ind);
        if (e instanceof Assign a) return "(" + assign(a, sc, ind) + ")";
        if (e instanceof Range r) return "Z.op(\"..\", " + expr(r.from(), sc, ind) + ", " + expr(r.to(), sc, ind) + ")";
        throw new IllegalStateException("Unexpected expr: " + e);
    }

    /**
     * A lambda. Rhino shares one binding of a loop variable between all iterations, while a ZenScript closure keeps the value
     * it saw when it was created; a lambda that reads loop-local variables of the enclosing function therefore gets them
     * bound by value: {@code (function (x) { return function (...) { ... }; })(x)}.
     */
    private String lambda(Lambda l, Scope sc, int ind) {
        Capture c = new Capture(sc, new java.util.LinkedHashSet<>());
        captures.push(c);
        String fn;
        try {
            fn = function("function ", l.params(), l.body(), sc, ind, false);
        } finally {
            captures.pop();
        }
        if (c.names().isEmpty()) {
            return fn;
        }
        String names = String.join(", ", c.names());
        return "(function (" + names + ") { return " + fn + "; })(" + names + ")";
    }

    /** A read or write of a local variable; records it for every lambda being emitted that it is captured by. */
    private String capture(String name, Sym sym, Scope sc) {
        if (sym.loopLocal() && !captures.isEmpty()) {
            Scope decl = sc.owner(name);
            for (Capture c : captures) {
                // declared outside this lambda: c.scope() is the scope the lambda was written in
                if (decl != null && c.scope().within(decl)) {
                    c.names().add(sym.js());
                }
            }
        }
        return sym.js();
    }

    /**
     * A number literal. JavaScript has one number type, so a float literal with a whole value ({@code 2.0}, {@code 5f}) is
     * marked {@code Z.float(2.0)}: the runtime keeps it a float (a {@link Float}, which Rhino passes back to Java as is) and
     * divides it as a float, while plain whole numbers divide as integers, as in ZenScript.
     */
    private static String number(Num n) {
        return isMarkedFloat(n) ? "Z.float(" + n.js() + ")" : n.js();
    }

    private static boolean isMarkedFloat(Num n) {
        if (!n.isFloat()) {
            return false;
        }
        try {
            double v = Double.parseDouble(n.js());
            return v == Math.rint(v) && !Double.isInfinite(v);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** A condition: native boolean operators stay as they are, anything else goes through {@code Z.truthy}. */
    private String cond(Expr e, Scope sc, int ind) {
        if (e instanceof Bool || e instanceof Unary u && u.op().equals("!")
                || e instanceof Binary b && (b.op().equals("&&") || b.op().equals("||"))) {
            return expr(e, sc, ind);
        }
        return "Z.truthy(" + expr(e, sc, ind) + ")";
    }

    private String list(List<Expr> items, Scope sc, int ind) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            out.append(i > 0 ? ", " : "").append(expr(items.get(i), sc, ind));
        }
        return out.toString();
    }

    private String thisRef(Scope sc) {
        return sc.inMethod() ? "__this" : "this";
    }

    private String nameRead(Name n, Scope sc) {
        Sym sym = sc.lookup(n.name());
        if (sym == null || sym.kind() == Kind.GLOBAL) {
            return "Z.global(" + str(n.name()) + ")";
        }
        return switch (sym.kind()) {
            case VAR -> capture(n.name(), sym, sc);
            case FUNC, CLASS -> sym.js();
            case FIELD -> thisRef(sc) + prop(n.name());
            case METHOD -> thisRef(sc) + prop(n.name()) + ".bind(" + thisRef(sc) + ")";
            case SFIELD, SMETHOD -> sym.owner().js + prop(n.name());
            case GLOBAL -> throw new IllegalStateException();
        };
    }

    /** A zenClass declared in this file, when {@code e} names one. */
    private static ClassInfo localClass(Expr e, Scope sc) {
        if (e instanceof Name n) {
            Sym sym = sc.lookup(n.name());
            if (sym != null && sym.kind() == Kind.CLASS) {
                return sym.owner();
            }
        }
        return null;
    }

    private String memberRead(Member m, Scope sc, int ind) {
        if (m.target() instanceof This) {
            return thisRef(sc) + prop(m.name());
        }
        ClassInfo ci = localClass(m.target(), sc);
        if (ci != null && (ci.staticFields.contains(m.name()) || ci.staticMethods.contains(m.name()))) {
            return ci.js + prop(m.name());
        }
        return "Z.get(" + expr(m.target(), sc, ind) + ", " + str(m.name()) + ")";
    }

    private String call(Call c, Scope sc, int ind) {
        String args = list(c.args(), sc, ind);
        if (c.callee() instanceof Name n) {
            Sym sym = sc.lookup(n.name());
            if (sym != null) {
                switch (sym.kind()) {
                    case FUNC -> {
                        return sym.js() + "(" + args + ")";
                    }
                    case CLASS -> {
                        return "new " + sym.js() + "(" + args + ")";
                    }
                    case METHOD -> {
                        return thisRef(sc) + prop(n.name()) + "(" + args + ")";
                    }
                    case SMETHOD -> {
                        return sym.owner().js + prop(n.name()) + "(" + args + ")";
                    }
                    default -> {
                    }
                }
            }
        } else if (c.callee() instanceof Member m) {
            if (m.target() instanceof This) {
                return thisRef(sc) + prop(m.name()) + "(" + args + ")";
            }
            ClassInfo ci = localClass(m.target(), sc);
            if (ci != null && ci.staticMethods.contains(m.name())) {
                return ci.js + prop(m.name()) + "(" + args + ")";
            }
            return "Z.call(" + expr(m.target(), sc, ind) + ", " + str(m.name()) + ", [" + args + "])";
        }
        return "Z.invoke(" + expr(c.callee(), sc, ind) + ", [" + args + "])";
    }

    private String assign(Assign a, Scope sc, int ind) {
        String op = a.op().equals("=") ? null : a.op().substring(0, 1);
        Expr target = a.target();
        String value = expr(a.value(), sc, ind);
        if (op != null) {
            String current;
            if (target instanceof Name n) current = nameRead(n, sc);
            else if (target instanceof Member m) current = memberRead(m, sc, ind);
            else if (target instanceof Index i) current = "Z.index(" + expr(i.target(), sc, ind) + ", " + expr(i.index(), sc, ind) + ")";
            else throw new Unsupported(a.line(), "compound assignment to an expression");
            value = "Z.op(" + str(op) + ", " + current + ", " + value + ")";
        }
        if (target instanceof Name n) {
            Sym sym = sc.lookup(n.name());
            if (sym == null || sym.kind() == Kind.GLOBAL) {
                throw new Unsupported(a.line(), "assignment to " + n.name() + ", which is not declared in this script");
            }
            return switch (sym.kind()) {
                case VAR -> capture(n.name(), sym, sc) + " = " + value;
                case FIELD -> thisRef(sc) + prop(n.name()) + " = " + value;
                case SFIELD -> sym.owner().js + prop(n.name()) + " = " + value;
                default -> throw new Unsupported(a.line(), "assignment to " + n.name() + ", which is not a variable");
            };
        } else if (target instanceof Member m) {
            if (m.target() instanceof This) {
                return thisRef(sc) + prop(m.name()) + " = " + value;
            }
            ClassInfo ci = localClass(m.target(), sc);
            if (ci != null && ci.staticFields.contains(m.name())) {
                return ci.js + prop(m.name()) + " = " + value;
            }
            return "Z.set(" + expr(m.target(), sc, ind) + ", " + str(m.name()) + ", " + value + ")";
        } else if (target instanceof Index i) {
            return "Z.setIndex(" + expr(i.target(), sc, ind) + ", " + expr(i.index(), sc, ind) + ", " + value + ")";
        } else {
            throw new Unsupported(a.line(), "assignment to an expression");
        }
    }

    // ---- names ----

    /**
     * Declares a ZenScript name in a JavaScript block and returns its JavaScript name: reserved words get a '_' suffix, and a
     * name already declared in the same block (or shadowing an outer one its own initializer reads) gets a fresh '$n' name,
     * so the emitted code never redeclares a name or reads one in its temporal dead zone.
     */
    private String declare(Scope sc, String name, Kind kind, String initText) {
        String base = safe(name);
        String js = base;
        boolean selfReference = initText != null && sc.lookup(name) != null
                && Pattern.compile("(?<![\\w$.\"])" + Pattern.quote(base) + "(?![\\w$])").matcher(initText).find();
        for (int n = 1; sc.js.contains(js) || selfReference && js.equals(base); n++) {
            js = base + "$" + n;
        }
        sc.js.add(js);
        sc.syms.put(name, new Sym(kind, js, null, sc.inLoop));
        return js;
    }

    private static String safe(String name) {
        return RESERVED.contains(name) || name.startsWith("__") ? name + "_" : name;
    }

    private static String prop(String name) {
        return JS_IDENT.matcher(name).matches() && !RESERVED.contains(name) ? "." + name : "[" + str(name) + "]";
    }

    // ---- output helpers ----

    private void diag(int line, String message) {
        diagnostics.add(new ZenTranslator.Diagnostic(line, message));
    }

    private String unsupportedCall(Pos pos, int line) {
        return "Z.unsupported(" + str(shortText(pos)) + ", " + line + ")";
    }

    private String shortText(Pos pos) {
        String s = source.substring(Math.min(pos.start(), source.length()), Math.min(Math.max(pos.end(), pos.start()), source.length()));
        int nl = s.indexOf('\n');
        if (nl >= 0) {
            s = s.substring(0, nl);
        }
        s = s.trim().replaceAll("\\s+", " ");
        return s.length() > 80 ? s.substring(0, 77) + "..." : s;
    }

    /** A JavaScript string literal (double quotes, ASCII only). */
    static String str(String s) {
        StringBuilder out = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20 || c > 0x7e) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
