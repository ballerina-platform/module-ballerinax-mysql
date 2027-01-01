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

package io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer;

import io.ballerina.compiler.api.SemanticModel;
import io.ballerina.compiler.api.symbols.ParameterSymbol;
import io.ballerina.compiler.api.symbols.Symbol;
import io.ballerina.compiler.syntax.tree.ExpressionNode;
import io.ballerina.compiler.syntax.tree.FunctionArgumentNode;
import io.ballerina.compiler.syntax.tree.NamedArgumentNode;
import io.ballerina.compiler.syntax.tree.PositionalArgumentNode;
import io.ballerina.compiler.syntax.tree.SeparatedNodeList;
import io.ballerina.projects.Document;
import io.ballerina.scan.IssueDetails;
import io.ballerina.scan.Reporter;
import io.ballerina.tools.diagnostics.Location;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Represents the context of a {@code mysql:Client} initialization being analyzed.
 */
public class ClientInitializationContext {

    private static final String QUOTED_IDENTIFIER_PREFIX = "'";

    private final Reporter reporter;
    private final Document document;
    private final SemanticModel semanticModel;
    private final Location initializationLocation;
    private final Map<String, ExpressionNode> arguments;

    public ClientInitializationContext(Reporter reporter, Document document, SemanticModel semanticModel,
                                       ExpressionNode newExpression, List<String> initParameterNames,
                                       SeparatedNodeList<FunctionArgumentNode> arguments) {
        this.reporter = reporter;
        this.document = document;
        this.semanticModel = semanticModel;
        this.initializationLocation = newExpression.location();
        Map<String, ExpressionNode> bound = new HashMap<>();
        int position = 0;
        for (FunctionArgumentNode argument : arguments) {
            if (argument instanceof PositionalArgumentNode positionalArgument) {
                if (position < initParameterNames.size()) {
                    bound.put(initParameterNames.get(position), positionalArgument.expression());
                }
                position++;
            } else if (argument instanceof NamedArgumentNode namedArgument) {
                bound.put(getParameterName(namedArgument), namedArgument.expression());
            }
        }
        this.arguments = Map.copyOf(bound);
    }

    // The bound parameter's declared name, so that quoted and escaped spellings such as `'password` match it.
    private String getParameterName(NamedArgumentNode namedArgument) {
        String written = namedArgument.argumentName().name().text();
        return this.semanticModel.symbol(namedArgument.argumentName())
                .filter(ParameterSymbol.class::isInstance)
                .flatMap(Symbol::getName)
                .orElse(written.startsWith(QUOTED_IDENTIFIER_PREFIX) ? written.substring(1) : written);
    }

    public Location getInitializationLocation() {
        return this.initializationLocation;
    }

    /**
     * Get the argument for a parameter, whether it was passed by name or by position.
     */
    public Optional<ExpressionNode> getArgument(String parameterName) {
        return Optional.ofNullable(this.arguments.get(parameterName));
    }

    public Optional<Symbol> getSymbol(ExpressionNode expression) {
        return this.semanticModel.symbol(expression);
    }

    /**
     * Report an issue against this client initialization, with a message and a hint that each quote a piece of code.
     * <p>
     * The scan tool sets each only when its code can be quoted; otherwise the issue uses the one of its rule in
     * {@code rules.json}. A scan tool older than 1.0.0 takes neither, so the issue then uses both of its rule.
     *
     * @param location      the location to report at
     * @param ruleId        the rule reporting the issue
     * @param messageFormat the message, with a {@code %s} for its code
     * @param messageCode   the code the message quotes
     * @param hintFormat    the hint, with a {@code %s} for its code
     * @param hintCode      the code the hint quotes
     */
    public void reportIssue(Location location, int ruleId, String messageFormat, String messageCode,
                            String hintFormat, String hintCode) {
        if (!ScanToolCompatibility.supportsIssueDetails()) {
            this.reporter.reportIssue(this.document, location, ruleId);
            return;
        }
        this.reporter.reportIssue(this.document, location, ruleId, IssueDetails.builder()
                .message(messageFormat, messageCode)
                .hint(hintFormat, hintCode)
                .build());
    }
}
