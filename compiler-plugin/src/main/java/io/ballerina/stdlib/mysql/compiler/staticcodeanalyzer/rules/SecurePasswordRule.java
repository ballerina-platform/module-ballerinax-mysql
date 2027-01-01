/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org)
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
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

package io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.rules;

import io.ballerina.compiler.api.symbols.ConstantSymbol;
import io.ballerina.compiler.api.values.ConstantValue;
import io.ballerina.compiler.syntax.tree.BasicLiteralNode;
import io.ballerina.compiler.syntax.tree.BracedExpressionNode;
import io.ballerina.compiler.syntax.tree.ExpressionNode;
import io.ballerina.compiler.syntax.tree.TemplateExpressionNode;
import io.ballerina.compiler.syntax.tree.TypeCastExpressionNode;
import io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.ClientInitializationContext;
import io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.ScanToolCompatibility;

import static io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.MySQLRule.USE_SECURE_PASSWORD;

/**
 * Rule to detect a {@code mysql:Client} initialized with an empty password.
 * A nil or omitted password is not reported, since certificate or socket authentication needs none.
 */
public class SecurePasswordRule implements ClientInitializationRule {

    private static final String MESSAGE = "The MySQL client is created with the empty password `%s`.";
    private static final String HINT =
            "Replace `%s` with a strong password, read from a configurable variable without a default value.";
    private static final String PASSWORD_PARAM = "password";
    private static final String EMPTY_STRING_LITERAL = "\"\"";

    @Override
    public void analyze(ClientInitializationContext context) {
        context.getArgument(PASSWORD_PARAM)
                .filter(password -> isEmptyPassword(context, password))
                .map(ScanToolCompatibility::code)
                .ifPresent(password -> context.reportIssue(context.getInitializationLocation(), getRuleId(), MESSAGE,
                        password, HINT, password));
    }

    private static boolean isEmptyPassword(ClientInitializationContext context, ExpressionNode password) {
        if (password instanceof BracedExpressionNode braced) {
            return isEmptyPassword(context, braced.expression());
        }
        if (password instanceof TypeCastExpressionNode typeCast) {
            return isEmptyPassword(context, typeCast.expression());
        }
        return switch (password.kind()) {
            case STRING_LITERAL -> EMPTY_STRING_LITERAL.equals(((BasicLiteralNode) password).literalToken().text());
            case STRING_TEMPLATE_EXPRESSION -> ((TemplateExpressionNode) password).content().isEmpty();
            case SIMPLE_NAME_REFERENCE, QUALIFIED_NAME_REFERENCE -> context.getSymbol(password)
                    .filter(ConstantSymbol.class::isInstance)
                    .map(symbol -> isEmptyString(((ConstantSymbol) symbol).constValue()))
                    .orElse(false);
            default -> false;
        };
    }

    private static boolean isEmptyString(Object constantValue) {
        Object value = constantValue instanceof ConstantValue wrapped ? wrapped.value() : constantValue;
        return "".equals(value);
    }

    @Override
    public int getRuleId() {
        return USE_SECURE_PASSWORD.getId();
    }

    @Override
    public boolean isApplicable(ClientInitializationContext context) {
        return true;
    }
}
