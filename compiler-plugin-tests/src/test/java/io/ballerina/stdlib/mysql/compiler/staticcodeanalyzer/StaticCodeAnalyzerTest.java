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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.ballerina.projects.Project;
import io.ballerina.projects.ProjectEnvironmentBuilder;
import io.ballerina.projects.directory.BuildProject;
import io.ballerina.projects.environment.Environment;
import io.ballerina.projects.environment.EnvironmentBuilder;
import io.ballerina.scan.Issue;
import io.ballerina.scan.RuleKind;
import io.ballerina.scan.Source;
import io.ballerina.scan.test.Assertions;
import io.ballerina.scan.test.TestOptions;
import io.ballerina.scan.test.TestRunner;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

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
        JsonArray rules = readRules();
        Assert.assertEquals(rules.size(), MySQLRule.values().length);
        for (MySQLRule rule : MySQLRule.values()) {
            JsonObject ruleNode = findRule(rules, rule.getId());
            Assert.assertEquals(ruleNode.get("kind").getAsString(), "VULNERABILITY");
            for (String field : List.of("name", "description", "fullDescription", "severity", "message", "hint",
                    "remediationEffort", "helpUri")) {
                Assert.assertTrue(ruleNode.has(field) && !ruleNode.get(field).getAsString().isBlank(),
                        "Rule " + rule.getId() + " is missing a " + field);
            }
        }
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
            List<String> expectedMessages = getExpectedMessages(rule);
            for (int index = 0; index < expectedLines.length; index++) {
                Assertions.assertIssue(issues, index, getRuleId(rule), MAIN_BAL, expectedLines[index],
                        expectedLines[index], Source.BUILT_IN);
                Assert.assertEquals(issues.get(index).message(), expectedMessages.get(index),
                        "Message of the issue at line " + expectedLines[index]);
            }
        }
    }

    // Lines are zero-based, as reported by the scan tool.
    private static int[] getExpectedIssueLines(MySQLRule rule) {
        return switch (rule) {
            case USE_SECURE_PASSWORD -> new int[]{36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47};
        };
    }

    // Each issue names the empty password, except where it cannot be quoted, as a template holds backticks
    private static List<String> getExpectedMessages(MySQLRule rule) {
        return switch (rule) {
            case USE_SECURE_PASSWORD -> Stream.of("\"\"", "\"\"", "\"\"", "\"\"", "(\"\")", "\"\"",
                            "EMPTY_PASSWORD", null, "\"\"", "<string>\"\"", "\"\"", "\"\"")
                    .map(password -> password == null
                            ? "The MySQL client is created with an empty password."
                            : "The MySQL client is created with the empty password `" + password + "`.")
                    .toList();
        };
    }

    private static String getRuleId(MySQLRule rule) {
        return "ballerinax/mysql:" + rule.getId();
    }

    private static List<Issue> scan(String packageName, ByteArrayOutputStream console) {
        Path packagePath = RESOURCE_PACKAGES_DIRECTORY.resolve(packageName);
        lockDependencies(packagePath);
        Project project = BuildProject.load(getEnvironmentBuilder(), packagePath);
        PrintStream output = new PrintStream(console, true, UTF_8);
        TestRunner testRunner = new TestRunner(TestOptions.builder(project).setOutputStream(output).build());
        testRunner.performScan();
        JsonArray rules = readRules();
        for (MySQLRule rule : MySQLRule.values()) {
            Assertions.assertRule(testRunner.getRules(), getRuleId(rule),
                    findRule(rules, rule.getId()).get("description").getAsString(), RuleKind.VULNERABILITY);
        }
        return testRunner.getIssues();
    }

    // The scan tool refuses a package whose dependencies are not locked in Dependencies.toml
    private static void lockDependencies(Path packagePath) {
        try {
            Files.deleteIfExists(packagePath.resolve("Dependencies.toml"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Project project = BuildProject.load(getEnvironmentBuilder(), packagePath);
        project.currentPackage().getResolution();
        project.save();
    }

    private static JsonArray readRules() {
        try {
            return JsonParser.parseString(Files.readString(JSON_RULES_FILE_PATH)).getAsJsonArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonObject findRule(JsonArray rules, int id) {
        for (JsonElement rule : rules) {
            if (rule.getAsJsonObject().get("id").getAsInt() == id) {
                return rule.getAsJsonObject();
            }
        }
        throw new AssertionError("Rule with id " + id + " not found in rules.json");
    }

    private static ProjectEnvironmentBuilder getEnvironmentBuilder() {
        Environment environment = EnvironmentBuilder.getBuilder().setBallerinaHome(DISTRIBUTION_PATH).build();
        return ProjectEnvironmentBuilder.getBuilder(environment);
    }
}
