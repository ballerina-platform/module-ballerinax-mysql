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
package io.ballerina.stdlib.mysql.compiler.analyzer;

import io.ballerina.compiler.syntax.tree.ExplicitNewExpressionNode;
import io.ballerina.compiler.syntax.tree.ExpressionNode;
import io.ballerina.compiler.syntax.tree.FunctionArgumentNode;
import io.ballerina.compiler.syntax.tree.ImplicitNewExpressionNode;
import io.ballerina.compiler.syntax.tree.MappingConstructorExpressionNode;
import io.ballerina.compiler.syntax.tree.MappingFieldNode;
import io.ballerina.compiler.syntax.tree.NamedArgumentNode;
import io.ballerina.compiler.syntax.tree.ParenthesizedArgList;
import io.ballerina.compiler.syntax.tree.PositionalArgumentNode;
import io.ballerina.compiler.syntax.tree.SeparatedNodeList;
import io.ballerina.compiler.syntax.tree.SpecificFieldNode;
import io.ballerina.projects.plugins.AnalysisTask;
import io.ballerina.projects.plugins.SyntaxNodeAnalysisContext;
import io.ballerina.stdlib.mysql.compiler.Constants;
import io.ballerina.stdlib.mysql.compiler.Utils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static io.ballerina.stdlib.mysql.compiler.Constants.CONNECTION_POOL_PARAM_NAME;
import static io.ballerina.stdlib.mysql.compiler.Constants.OPTIONS_PARAM_NAME;
import static io.ballerina.stdlib.mysql.compiler.MySQLDiagnosticsCode.SQL_101;
import static io.ballerina.stdlib.mysql.compiler.MySQLDiagnosticsCode.SQL_102;
import static io.ballerina.stdlib.mysql.compiler.MySQLDiagnosticsCode.SQL_103;

/**
 * Validate fields of sql:Connection pool fields.
 */
public class InitializerParamAnalyzer implements AnalysisTask<SyntaxNodeAnalysisContext> {

    private static final BigDecimal MIN_CONNECTION_LIFE_TIME = BigDecimal.valueOf(30);

    @Override
    public void perform(SyntaxNodeAnalysisContext ctx) {
        if (Utils.hasCompilationErrors(ctx)) {
            return;
        }

        if (!(Utils.isMySQLClientObject(ctx, ((ExpressionNode) ctx.node())))) {
            return;
        }

        SeparatedNodeList<FunctionArgumentNode> arguments;
        if (ctx.node() instanceof ImplicitNewExpressionNode) {
            Optional<ParenthesizedArgList> argList = ((ImplicitNewExpressionNode) ctx.node()).parenthesizedArgList();
            if (argList.isEmpty()) {
                return;
            }
            arguments = argList.get().arguments();
        } else {
            arguments = ((ExplicitNewExpressionNode) ctx.node()).parenthesizedArgList().arguments();
        }

        List<NamedArgumentNode> namedArgumentNodes = arguments.stream()
                .filter(argNode -> argNode instanceof NamedArgumentNode)
                .map(argNode -> (NamedArgumentNode) argNode)
                .collect(Collectors.toList());

        boolean namedNodeFound = namedArgumentNodes.size() > 0;

        ExpressionNode options = null;
        ExpressionNode connectionPool = null;
        if (namedNodeFound) {
            for (NamedArgumentNode node : namedArgumentNodes) {
                if (node.argumentName().name().text().equals(OPTIONS_PARAM_NAME)) {
                    options = node.expression();
                }
                if (node.argumentName().name().text().equals(CONNECTION_POOL_PARAM_NAME)) {
                    connectionPool = node.expression();
                }
            }
        } else if (arguments.size() == 7) {
            options = ((PositionalArgumentNode) arguments.get(5)).expression();
            connectionPool = ((PositionalArgumentNode) arguments.get(6)).expression();
        } else if (arguments.size() == 6) {
            options = ((PositionalArgumentNode) arguments.get(5)).expression();
        } else {
            return;
        }

        if (options instanceof MappingConstructorExpressionNode) {
            Utils.validateOptionConfig(ctx, (MappingConstructorExpressionNode) options);
        }
        if (connectionPool instanceof MappingConstructorExpressionNode) {
            for (MappingFieldNode field : ((MappingConstructorExpressionNode) connectionPool).fields()) {
                if (!(field instanceof SpecificFieldNode)) {
                    continue;
                }
                SpecificFieldNode specificFieldNode = (SpecificFieldNode) field;
                Optional<ExpressionNode> valueExpr = specificFieldNode.valueExpr();
                if (valueExpr.isEmpty()) {
                    continue;
                }
                validateConnectionPool(ctx, Utils.getFieldName(specificFieldNode), valueExpr.get());
            }
        }
    }

    private void validateConnectionPool(SyntaxNodeAnalysisContext ctx, String name, ExpressionNode valueNode) {
        Optional<BigDecimal> value = Utils.getNumericLiteralValue(valueNode);
        if (value.isEmpty()) {
            return;
        }
        switch (name) {
            case Constants.ConnectionPool.MAX_OPEN_CONNECTIONS:
                if (value.get().compareTo(BigDecimal.ONE) < 0) {
                    Utils.reportDiagnostic(ctx, SQL_101, valueNode);
                }
                break;
            case Constants.ConnectionPool.MIN_IDLE_CONNECTIONS:
                if (value.get().signum() < 0) {
                    Utils.reportDiagnostic(ctx, SQL_102, valueNode);
                }
                break;
            case Constants.ConnectionPool.MAX_CONNECTION_LIFE_TIME:
                if (value.get().signum() < 0 ||
                        (value.get().signum() > 0 && value.get().compareTo(MIN_CONNECTION_LIFE_TIME) < 0)) {
                    Utils.reportDiagnostic(ctx, SQL_103, valueNode);
                }
                break;
            default:
                // Can ignore all other fields
        }
    }
}
