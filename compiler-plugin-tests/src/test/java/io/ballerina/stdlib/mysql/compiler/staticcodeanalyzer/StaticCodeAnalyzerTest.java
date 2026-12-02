/*
 * Copyright (c) 2025, WSO2 LLC. (http://www.wso2.org)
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

import io.ballerina.projects.Project;
import io.ballerina.projects.ProjectEnvironmentBuilder;
import io.ballerina.projects.directory.BuildProject;
import io.ballerina.projects.environment.Environment;
import io.ballerina.projects.environment.EnvironmentBuilder;
import io.ballerina.scan.Issue;
import io.ballerina.scan.Source;
import io.ballerina.scan.test.Assertions;
import io.ballerina.scan.test.TestOptions;
import io.ballerina.scan.test.TestRunner;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

public class StaticCodeAnalyzerTest {
    private static final Path RESOURCE_PACKAGES_DIRECTORY = Paths
            .get("src", "test", "resources", "static_code_analyzer", "ballerina_packages").toAbsolutePath();
    private static final Path JSON_RULES_FILE_PATH = Paths
            .get("../", "compiler-plugin", "src", "main", "resources", "rules.json").toAbsolutePath();
    private static final Path DISTRIBUTION_PATH = Paths.get("../", "target", "ballerina-runtime").toAbsolutePath();
    private static final String MAIN_BAL = "main.bal";

    @Test
    public void validateRulesJson() throws IOException {
        String expectedRules = "[" + Arrays.stream(MySQLRule.values())
                .map(MySQLRule::toString).collect(Collectors.joining(",")) + "]";
        String actualRules = Files.readString(JSON_RULES_FILE_PATH);
        Assert.assertEquals(normalizeJson(actualRules), normalizeJson(expectedRules));
    }

    @Test
    public void testStaticCodeRules() {
        for (MySQLRule rule : MySQLRule.values()) {
            ByteArrayOutputStream console = new ByteArrayOutputStream();
            List<Issue> issues = scan("rule" + rule.getId(), console).stream()
                    .sorted(Comparator.comparingInt(issue -> issue.location().lineRange().startLine().line()))
                    .toList();
            int[] expectedLines = getExpectedIssueLines(rule);
            Assert.assertEquals(issues.size(), expectedLines.length, console.toString(UTF_8));
            for (int index = 0; index < expectedLines.length; index++) {
                Assertions.assertIssue(issues, index, getRuleId(rule), MAIN_BAL, expectedLines[index],
                        expectedLines[index], Source.BUILT_IN);
            }
        }
    }

    // Lines are zero-based, as reported by the scan tool.
    private static int[] getExpectedIssueLines(MySQLRule rule) {
        return switch (rule) {
            case USE_SECURE_PASSWORD -> new int[]{36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47};
        };
    }

    private static String getRuleId(MySQLRule rule) {
        return "ballerinax/mysql:" + rule.getId();
    }

    private static List<Issue> scan(String packageName, ByteArrayOutputStream console) {
        Project project = BuildProject.load(getEnvironmentBuilder(), RESOURCE_PACKAGES_DIRECTORY.resolve(packageName));
        PrintStream output = new PrintStream(console, true, UTF_8);
        TestRunner testRunner = new TestRunner(TestOptions.builder(project).setOutputStream(output).build());
        testRunner.performScan();
        for (MySQLRule rule : MySQLRule.values()) {
            Assertions.assertRule(testRunner.getRules(), getRuleId(rule), rule.getRule().description(),
                    rule.getRule().kind());
        }
        return testRunner.getIssues();
    }

    private static ProjectEnvironmentBuilder getEnvironmentBuilder() {
        Environment environment = EnvironmentBuilder.getBuilder().setBallerinaHome(DISTRIBUTION_PATH).build();
        return ProjectEnvironmentBuilder.getBuilder(environment);
    }

    private static String normalizeJson(String json) {
        return json.replaceAll("\\s*\"\\s*", "\"")
                .replaceAll("\\s*:\\s*", ":")
                .replaceAll("\\s*,\\s*", ",")
                .replaceAll("\\s*\\{\\s*", "{")
                .replaceAll("\\s*}\\s*", "}")
                .replaceAll("\\s*\\[\\s*", "[")
                .replaceAll("\\s*]\\s*", "]");
    }
}
