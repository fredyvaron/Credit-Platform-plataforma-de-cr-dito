package com.fredy.risks_service.service.policy;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Fórmula aritmética de una variable derivada: números, códigos de variable, + - * /, paréntesis
 * y las funciones MIN(a, b) y MAX(a, b). No tiene acceso a clases, base de datos ni red, así que
 * el gerente de riesgo puede definirla desde la interfaz sin riesgo de ejecución de código.
 * El mismo código existe en policies-service (validación) y risks-service (evaluación).
 */
public final class ArithmeticExpression {

    static final int MAX_LENGTH = 1000;
    static final int MAX_NODES = 100;
    static final int MAX_DEPTH = 20;

    private sealed interface Node permits Num, Var, Neg, Bin, Fn {
    }

    private record Num(BigDecimal value) implements Node {
    }

    private record Var(String code) implements Node {
    }

    private record Neg(Node operand) implements Node {
    }

    private record Bin(char operator, Node left, Node right) implements Node {
    }

    private record Fn(String name, Node left, Node right) implements Node {
    }

    private final Node root;
    private final Set<String> variables;

    private ArithmeticExpression(Node root, Set<String> variables) {
        this.root = root;
        this.variables = Set.copyOf(variables);
    }

    public static ArithmeticExpression parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("La fórmula está vacía");
        }
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("La fórmula supera " + MAX_LENGTH + " caracteres");
        }
        Parser parser = new Parser(text);
        Node root = parser.expression(0);
        parser.skipSpaces();
        if (parser.position < text.length()) {
            throw parser.error("símbolo inesperado '" + text.charAt(parser.position) + "'");
        }
        return new ArithmeticExpression(root, parser.variables);
    }

    /** Códigos de variable que usa la fórmula. */
    public Set<String> variables() {
        return variables;
    }

    /** Resultado, o null si falta algún valor o hay división por cero. */
    public BigDecimal evaluate(Map<String, BigDecimal> values) {
        return evaluate(root, values);
    }

    private static BigDecimal evaluate(Node node, Map<String, BigDecimal> values) {
        return switch (node) {
            case Num number -> number.value();
            case Var variable -> values.get(variable.code());
            case Neg negation -> {
                BigDecimal value = evaluate(negation.operand(), values);
                yield value == null ? null : value.negate();
            }
            case Bin binary -> {
                BigDecimal left = evaluate(binary.left(), values);
                BigDecimal right = evaluate(binary.right(), values);
                if (left == null || right == null) {
                    yield null;
                }
                yield switch (binary.operator()) {
                    case '+' -> left.add(right);
                    case '-' -> left.subtract(right);
                    case '*' -> left.multiply(right, MathContext.DECIMAL64);
                    default -> right.signum() == 0 ? null : left.divide(right, MathContext.DECIMAL64);
                };
            }
            case Fn function -> {
                BigDecimal left = evaluate(function.left(), values);
                BigDecimal right = evaluate(function.right(), values);
                if (left == null || right == null) {
                    yield null;
                }
                yield "MIN".equals(function.name()) ? left.min(right) : left.max(right);
            }
        };
    }

    private static final class Parser {
        private final String text;
        private final Set<String> variables = new LinkedHashSet<>();
        private int position;
        private int nodes;

        Parser(String text) {
            this.text = text;
        }

        Node expression(int depth) {
            Node node = term(depth);
            while (true) {
                skipSpaces();
                if (peek('+') || peek('-')) {
                    char operator = text.charAt(position++);
                    node = count(new Bin(operator, node, term(depth)));
                } else {
                    return node;
                }
            }
        }

        private Node term(int depth) {
            Node node = factor(depth);
            while (true) {
                skipSpaces();
                if (peek('*') || peek('/')) {
                    char operator = text.charAt(position++);
                    node = count(new Bin(operator, node, factor(depth)));
                } else {
                    return node;
                }
            }
        }

        private Node factor(int depth) {
            if (depth > MAX_DEPTH) {
                throw error("la fórmula tiene demasiados niveles de anidación");
            }
            skipSpaces();
            if (position >= text.length()) {
                throw error("la fórmula termina de forma incompleta");
            }
            char current = text.charAt(position);
            if (current == '-') {
                position++;
                return count(new Neg(factor(depth + 1)));
            }
            if (current == '(') {
                position++;
                Node inner = expression(depth + 1);
                expect(')');
                return inner;
            }
            if (Character.isDigit(current)) {
                int start = position;
                while (position < text.length()
                        && (Character.isDigit(text.charAt(position)) || text.charAt(position) == '.')) {
                    position++;
                }
                try {
                    return count(new Num(new BigDecimal(text.substring(start, position))));
                } catch (NumberFormatException exception) {
                    throw error("número inválido '" + text.substring(start, position) + "'");
                }
            }
            if (Character.isLetter(current)) {
                int start = position;
                while (position < text.length()
                        && (Character.isLetterOrDigit(text.charAt(position)) || text.charAt(position) == '_')) {
                    position++;
                }
                String name = text.substring(start, position).toUpperCase();
                skipSpaces();
                if (peek('(')) {
                    if (!"MIN".equals(name) && !"MAX".equals(name)) {
                        throw error("función desconocida " + name + "; solo se admiten MIN y MAX");
                    }
                    position++;
                    Node left = expression(depth + 1);
                    expect(',');
                    Node right = expression(depth + 1);
                    expect(')');
                    return count(new Fn(name, left, right));
                }
                if (!name.matches("[A-Z][A-Z0-9_]{0,39}")) {
                    throw error("código de variable inválido " + name);
                }
                variables.add(name);
                return count(new Var(name));
            }
            throw error("símbolo inesperado '" + current + "'");
        }

        private Node count(Node node) {
            if (++nodes > MAX_NODES) {
                throw error("la fórmula es demasiado larga");
            }
            return node;
        }

        private void expect(char expected) {
            skipSpaces();
            if (!peek(expected)) {
                throw error("se esperaba '" + expected + "'");
            }
            position++;
        }

        private boolean peek(char expected) {
            return position < text.length() && text.charAt(position) == expected;
        }

        void skipSpaces() {
            while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
                position++;
            }
        }

        IllegalArgumentException error(String detail) {
            return new IllegalArgumentException("Fórmula inválida en la posición " + (position + 1) + ": " + detail);
        }
    }
}
