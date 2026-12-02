/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org)
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License");
 * You may not use this file except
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

import io.ballerina.compiler.api.symbols.ClassSymbol;
import io.ballerina.compiler.api.symbols.FunctionTypeSymbol;
import io.ballerina.compiler.api.symbols.MethodSymbol;
import io.ballerina.compiler.api.symbols.ModuleSymbol;
import io.ballerina.compiler.api.symbols.TypeReferenceTypeSymbol;
import io.ballerina.compiler.api.symbols.TypeSymbol;
import io.ballerina.compiler.api.symbols.UnionTypeSymbol;
import io.ballerina.compiler.syntax.tree.ExplicitNewExpressionNode;
import io.ballerina.compiler.syntax.tree.ExpressionNode;
import io.ballerina.compiler.syntax.tree.FunctionArgumentNode;
import io.ballerina.compiler.syntax.tree.ImplicitNewExpressionNode;
import io.ballerina.compiler.syntax.tree.ParenthesizedArgList;
import io.ballerina.compiler.syntax.tree.SeparatedNodeList;
import io.ballerina.projects.Document;
import io.ballerina.projects.plugins.AnalysisTask;
import io.ballerina.projects.plugins.SyntaxNodeAnalysisContext;
import io.ballerina.scan.Reporter;
import io.ballerina.stdlib.mysql.compiler.Constants;

import java.util.List;
import java.util.Optional;

/**
 * Analyzes {@code mysql:Client} initializations.
 */
public class ClientInitializationAnalyzer implements AnalysisTask<SyntaxNodeAnalysisContext> {

    private final Reporter reporter;
    private final ClientInitializationRulesEngine rulesEngine;

    public ClientInitializationAnalyzer(Reporter reporter) {
        this.reporter = reporter;
        this.rulesEngine = new ClientInitializationRulesEngine();
    }

    @Override
    public void perform(SyntaxNodeAnalysisContext context) {
        if (!(context.node() instanceof ExpressionNode newExpression)) {
            return;
        }
        Optional<ClassSymbol> mySQLClient = context.semanticModel().typeOf(newExpression)
                .flatMap(ClientInitializationAnalyzer::getMySQLClient);
        Optional<SeparatedNodeList<FunctionArgumentNode>> arguments = getArguments(newExpression);
        if (mySQLClient.isEmpty() || arguments.isEmpty()) {
            return;
        }
        rulesEngine.executeRules(new ClientInitializationContext(reporter, getDocument(context),
                context.semanticModel(), newExpression, getParameterNames(mySQLClient.get()), arguments.get()));
    }

    // Resolves through type references so that aliases such as `type Db mysql:Client;` are matched.
    private static Optional<ClassSymbol> getMySQLClient(TypeSymbol type) {
        if (type instanceof UnionTypeSymbol union) {
            return union.memberTypeDescriptors().stream()
                    .map(ClientInitializationAnalyzer::getMySQLClient)
                    .flatMap(Optional::stream)
                    .findFirst();
        }
        if (type instanceof TypeReferenceTypeSymbol typeReference) {
            return getMySQLClient(typeReference.typeDescriptor());
        }
        if (type instanceof ClassSymbol classSymbol
                && classSymbol.getName().filter(Constants.Client.CLIENT::equals).isPresent()
                && classSymbol.getModule().filter(ClientInitializationAnalyzer::isMySQLModule).isPresent()) {
            return Optional.of(classSymbol);
        }
        return Optional.empty();
    }

    private static boolean isMySQLModule(ModuleSymbol module) {
        return Constants.BALLERINAX.equals(module.id().orgName()) && Constants.MYSQL.equals(module.id().moduleName());
    }

    private static List<String> getParameterNames(ClassSymbol client) {
        return client.initMethod()
                .map(MethodSymbol::typeDescriptor)
                .flatMap(FunctionTypeSymbol::params)
                .map(parameters -> parameters.stream()
                        .map(parameter -> parameter.getName().orElse(""))
                        .toList())
                .orElse(List.of());
    }

    private static Optional<SeparatedNodeList<FunctionArgumentNode>> getArguments(ExpressionNode newExpression) {
        if (newExpression instanceof ImplicitNewExpressionNode implicitNew) {
            return implicitNew.parenthesizedArgList().map(ParenthesizedArgList::arguments);
        }
        if (newExpression instanceof ExplicitNewExpressionNode explicitNew) {
            return Optional.of(explicitNew.parenthesizedArgList().arguments());
        }
        return Optional.empty();
    }

    private static Document getDocument(SyntaxNodeAnalysisContext context) {
        return context.currentPackage().module(context.moduleId()).document(context.documentId());
    }
}
