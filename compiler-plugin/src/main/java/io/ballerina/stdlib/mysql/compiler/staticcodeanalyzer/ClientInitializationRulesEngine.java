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

import io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.rules.ClientInitializationRule;
import io.ballerina.stdlib.mysql.compiler.staticcodeanalyzer.rules.SecurePasswordRule;

import java.util.List;

/**
 * Engine to execute {@code mysql:Client} initialization rules.
 */
public class ClientInitializationRulesEngine {

    private final List<ClientInitializationRule> rules = List.of(new SecurePasswordRule());

    public void executeRules(ClientInitializationContext context) {
        for (ClientInitializationRule rule : rules) {
            if (rule.isApplicable(context)) {
                rule.analyze(context);
            }
        }
    }
}
