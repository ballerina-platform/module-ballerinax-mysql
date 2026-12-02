/*
 * Copyright (c) 2021, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package io.ballerina.stdlib.mysql.compiler;

import io.ballerina.compiler.api.symbols.ModuleSymbol;
import io.ballerina.compiler.api.symbols.TypeDescKind;
import io.ballerina.compiler.api.symbols.TypeReferenceTypeSymbol;
import io.ballerina.compiler.api.symbols.TypeSymbol;
import io.ballerina.compiler.api.symbols.UnionTypeSymbol;
import io.ballerina.compiler.syntax.tree.BasicLiteralNode;
import io.ballerina.compiler.syntax.tree.ExpressionNode;
import io.ballerina.compiler.syntax.tree.MappingConstructorExpressionNode;
import io.ballerina.compiler.syntax.tree.MappingFieldNode;
import io.ballerina.compiler.syntax.tree.Node;
import io.ballerina.compiler.syntax.tree.SpecificFieldNode;
import io.ballerina.compiler.syntax.tree.SyntaxKind;
import io.ballerina.compiler.syntax.tree.Token;
import io.ballerina.compiler.syntax.tree.UnaryExpressionNode;
import io.ballerina.projects.plugins.SyntaxNodeAnalysisContext;
import io.ballerina.tools.diagnostics.Diagnostic;
import io.ballerina.tools.diagnostics.DiagnosticFactory;
import io.ballerina.tools.diagnostics.DiagnosticInfo;
import io.ballerina.tools.diagnostics.DiagnosticSeverity;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.Locale;
import java.util.Optional;

import static io.ballerina.stdlib.mysql.compiler.Constants.UNNECESSARY_CHARS_REGEX;
import static io.ballerina.stdlib.mysql.compiler.MySQLDiagnosticsCode.MYSQL_101;

/**
 * Utils class.
 */
public class Utils {

    private static final BigDecimal MIN_DECIMAL_MAGNITUDE =
            new BigDecimal("1.000000000000000000000000000000000e-6143");

    private Utils() {
    }

    public static boolean hasCompilationErrors(SyntaxNodeAnalysisContext ctx) {
        for (Diagnostic diagnostic : ctx.compilation().diagnosticResult().diagnostics()) {
            if (diagnostic.diagnosticInfo().severity() == DiagnosticSeverity.ERROR) {
                return true;
            }
        }
        return false;
    }

    public static boolean isMySQLClientObject(SyntaxNodeAnalysisContext ctx, ExpressionNode node) {
        Optional<TypeSymbol> objectType = ctx.semanticModel().typeOf(node);
        if (objectType.isEmpty()) {
            return false;
        }
        if (objectType.get().typeKind() == TypeDescKind.UNION) {
            return ((UnionTypeSymbol) objectType.get()).memberTypeDescriptors().stream()
                    .filter(typeDescriptor -> typeDescriptor instanceof TypeReferenceTypeSymbol)
                    .map(typeReferenceTypeSymbol -> (TypeReferenceTypeSymbol) typeReferenceTypeSymbol)
                    .anyMatch(Utils::isMySQLClientObject);
        }
        if (objectType.get() instanceof TypeReferenceTypeSymbol) {
            return isMySQLClientObject(((TypeReferenceTypeSymbol) objectType.get()));
        }
        return false;
    }

    public static boolean isMySQLClientObject(TypeReferenceTypeSymbol typeReference) {
        Optional<ModuleSymbol> optionalModuleSymbol = typeReference.getModule();
        if (optionalModuleSymbol.isEmpty()) {
            return false;
        }
        ModuleSymbol module = optionalModuleSymbol.get();
        if (!(module.id().orgName().equals(Constants.BALLERINAX) && module.id().moduleName().equals(Constants.MYSQL))) {
            return false;
        }
        String objectName = typeReference.definition().getName().get();
        return objectName.equals(Constants.Client.CLIENT);
    }

    public static void validateOptionConfig(SyntaxNodeAnalysisContext ctx, MappingConstructorExpressionNode options) {
        for (MappingFieldNode field : options.fields()) {
            if (field instanceof SpecificFieldNode specificFieldNode
                    && specificFieldNode.valueExpr().isPresent()) {
                validateOptions(ctx, getFieldName(specificFieldNode), specificFieldNode.valueExpr().get());
            }
        }
    }

    public static void validateOptions(SyntaxNodeAnalysisContext ctx, String name, ExpressionNode valueNode) {
        switch (name) {
            case Constants.Options.CONNECTION_TIMEOUT:
            case Constants.Options.SOCKET_TIMEOUT:
                Optional<BigDecimal> value = getNumericLiteralValue(valueNode);
                if (value.isPresent() && value.get().signum() < 0) {
                    reportDiagnostic(ctx, MYSQL_101, valueNode);
                }
                break;
            case Constants.Options.FAILOVER:
                if (valueNode instanceof MappingConstructorExpressionNode) {
                    validateFailOverConfig(ctx, (MappingConstructorExpressionNode) valueNode);
                }
                break;
            default:
                // Can ignore all other fields
        }
    }

    public static void validateFailOverConfig(SyntaxNodeAnalysisContext ctx, MappingConstructorExpressionNode node) {
        for (MappingFieldNode field : node.fields()) {
            if (field instanceof SpecificFieldNode specificFieldNode
                    && specificFieldNode.valueExpr().isPresent()) {
                validateFailover(ctx, getFieldName(specificFieldNode), specificFieldNode.valueExpr().get());
            }
        }
    }

    private static void validateFailover(SyntaxNodeAnalysisContext ctx, String name, ExpressionNode valueNode) {
        if (name.equals(Constants.FailOver.QUERY_BEFORE_RETRY) || name.equals(Constants.FailOver.TIME_BEFORE_RETRY)) {
            Optional<BigDecimal> value = getNumericLiteralValue(valueNode);
            if (value.isPresent() && value.get().signum() < 0) {
                reportDiagnostic(ctx, MYSQL_101, valueNode);
            }
        }
    }

    public static String getFieldName(SpecificFieldNode field) {
        return field.fieldName().toString().trim().replaceAll(UNNECESSARY_CHARS_REGEX, "");
    }

    public static void reportDiagnostic(SyntaxNodeAnalysisContext ctx, MySQLDiagnosticsCode code, Node node) {
        DiagnosticInfo diagnosticInfo = new DiagnosticInfo(code.getCode(), code.getMessage(), code.getSeverity());
        ctx.reportDiagnostic(DiagnosticFactory.createDiagnostic(diagnosticInfo, node.location()));
    }

    /**
     * Returns the value of a numeric literal, optionally preceded by a unary minus.
     *
     * @param valueNode the expression to evaluate
     * @return the value of the literal, or empty when the expression is not a numeric literal
     */
    public static Optional<BigDecimal> getNumericLiteralValue(ExpressionNode valueNode) {
        boolean negative = false;
        ExpressionNode literalNode = valueNode;
        if (valueNode instanceof UnaryExpressionNode) {
            UnaryExpressionNode unaryExpressionNode = (UnaryExpressionNode) valueNode;
            if (unaryExpressionNode.unaryOperator().kind() != SyntaxKind.MINUS_TOKEN) {
                return Optional.empty();
            }
            negative = true;
            literalNode = unaryExpressionNode.expression();
        }
        if (!(literalNode instanceof BasicLiteralNode) || literalNode.kind() != SyntaxKind.NUMERIC_LITERAL) {
            return Optional.empty();
        }
        Token literalToken = ((BasicLiteralNode) literalNode).literalToken();
        try {
            BigDecimal value = parseNumericLiteral(literalToken.kind(), literalToken.text());
            return Optional.of(negative ? value.negate() : value);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static BigDecimal parseNumericLiteral(SyntaxKind kind, String text) {
        String literal = text.trim().toLowerCase(Locale.ROOT);
        switch (kind) {
            case HEX_INTEGER_LITERAL_TOKEN:
                return new BigDecimal(new BigInteger(literal.substring(2), 16));
            case HEX_FLOATING_POINT_LITERAL_TOKEN:
                // Java requires the binary exponent that Ballerina makes optional.
                return BigDecimal.valueOf(Double.parseDouble(literal.contains("p") ? literal : literal + "p0"));
            default:
                // A decimal holds 34 significant digits and no non-zero magnitude below the smallest one.
                BigDecimal value = new BigDecimal(literal.replaceAll("[df]$", ""), MathContext.DECIMAL128);
                return value.abs().compareTo(MIN_DECIMAL_MAGNITUDE) < 0 ? BigDecimal.ZERO : value;
        }
    }
}
