// Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/sql;
import ballerina/test;

final FailoverServer[] & readonly priorityFailoverServers = [{host: "localhost", port: 3305}];
configurable string storePassword = ?;

// Each case gives a driver property a value that fails the client creation when the driver receives it.
function typedOptionPriorityCases() returns map<[Options, string, string]> {
    SecureSocket ssl = {
        mode: SSL_VERIFY_CA,
        key: {path: clientStorePath, password: storePassword},
        cert: {path: trustStorePath, password: storePassword}
    };
    return {
        "connectTimeout": [{}, "connectTimeout", "invalid"],
        "socketTimeout": [{socketTimeout: 30}, "socketTimeout", "invalid"],
        "socketTimeout default": [{}, "socketTimeout", "invalid"],
        "serverTimezone": [{serverTimezone: "Asia/Colombo"}, "serverTimezone", "Invalid/Zone"],
        "ssl.mode": [{ssl}, "sslMode", "INVALID"],
        "ssl.key.path": [{ssl}, "clientCertificateKeyStoreUrl", "file:/no/such/keystore.p12"],
        "ssl.key store secret": [{ssl}, "clientCertificateKeyStorePassword", "invalid"],
        "ssl.key type": [{ssl}, "clientCertificateKeyStoreType", "INVALID"],
        "ssl.cert.path": [{ssl}, "trustCertificateKeyStoreUrl", "file:/no/such/truststore.p12"],
        "ssl.cert store secret": [{ssl}, "trustCertificateKeyStorePassword", "invalid"],
        "ssl.cert type": [{ssl}, "trustCertificateKeyStoreType", "INVALID"],
        "failoverConfig.timeBeforeRetry": [
            {failoverConfig: {failoverServers: priorityFailoverServers, timeBeforeRetry: 10}},
            "secondsBeforeRetryMaster",
            "invalid"
        ],
        "failoverConfig.queriesBeforeRetry": [
            {failoverConfig: {failoverServers: priorityFailoverServers, queriesBeforeRetry: 10}},
            "queriesBeforeRetryMaster",
            "invalid"
        ]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: typedOptionPriorityCases
}
function testEachTypedOptionPriorityOverProperties(Options options, string name, string value) returns error? {
    options.properties = {[name]: value};
    Client dbClient = check new (user = user, password = password, database = sslDB, port = sslPort,
        options = options);
    check dbClient.close();
}

// The same property values without the typed option, which shows that each value does fail the client creation.
function propertyWithoutTypedOptionCases() returns map<[Options, string, string]> {
    return {
        "serverTimezone": [{}, "serverTimezone", "Invalid/Zone"],
        "ssl.mode": [{}, "sslMode", "INVALID"],
        "ssl.key.path": [{ssl: {mode: SSL_REQUIRED}}, "clientCertificateKeyStoreUrl", "file:/no/such/keystore.p12"],
        "ssl.cert.path": [
            {ssl: {mode: SSL_VERIFY_CA}},
            "trustCertificateKeyStoreUrl",
            "file:/no/such/truststore.p12"
        ],
        "failoverConfig.timeBeforeRetry": [
            {failoverConfig: {failoverServers: priorityFailoverServers}},
            "secondsBeforeRetryMaster",
            "invalid"
        ],
        "failoverConfig.queriesBeforeRetry": [
            {failoverConfig: {failoverServers: priorityFailoverServers}},
            "queriesBeforeRetryMaster",
            "invalid"
        ]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: propertyWithoutTypedOptionCases
}
function testEachPropertyWithoutTypedOption(Options options, string name, string value) {
    options.properties = {[name]: value};
    Client|sql:Error dbClient = new (user = user, password = password, database = sslDB, port = sslPort,
        options = options);
    test:assertTrue(dbClient is sql:Error, string `The '${name}' property is not applied.`);
}

function failoverReadOnlyCases() returns map<[boolean, map<string|int|boolean>, int]> {
    return {
        "typed false over property true": [false, {failOverReadOnly: true}, 0],
        "typed true without property": [true, {}, 1]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: failoverReadOnlyCases
}
function testFailoverReadOnlyPriorityOverProperties(boolean failoverReadOnly, map<string|int|boolean> properties,
        int expectedReadOnly) returns error? {
    Client dbClient = check new (user = user, password = password, database = connectDB, port = 5506,
        options = {
            failoverConfig: {failoverServers: priorityFailoverServers, failoverReadOnly},
            properties
        }
    );
    int|sql:Error readOnly = dbClient->queryRow(`SELECT @@session.transaction_read_only`);
    check dbClient.close();
    test:assertEquals(readOnly, expectedReadOnly);
}
