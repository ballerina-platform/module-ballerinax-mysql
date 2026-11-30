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

import ballerina/test;

@test:Config {
    groups: ["connection", "url-syntax"]
}
function testUrlSyntaxWarningForPlainValues() {
    string[] flagged = warnOnUrlSyntax({
        host: "db.example.com",
        port: 3306,
        user: "root",
        password: "p?a&s;s=w(o)r#d,/",
        database: "shop_db",
        options: {failoverConfig: {failoverServers: [{host: "replica-1.example.com", port: 3306}]}},
        connectionPool: ()
    });
    test:assertEquals(flagged, []);
}

@test:Config {
    groups: ["connection", "url-syntax"]
}
function testUrlSyntaxWarningWithoutDatabaseAndOptions() {
    string[] flagged = warnOnUrlSyntax({
        host: "localhost",
        port: 3306,
        user: "root",
        password: (),
        database: (),
        options: (),
        connectionPool: ()
    });
    test:assertEquals(flagged, []);
}

@test:Config {
    groups: ["connection", "url-syntax"]
}
function testUrlSyntaxWarningForEachCharacter() {
    foreach string c in ["/", "?", "&", ";", "=", "(", ")", "#", ","] {
        string[] flagged = warnOnUrlSyntax({
            host: "localhost",
            port: 3306,
            user: "root",
            password: (),
            database: "shop" + c + "db",
            options: (),
            connectionPool: ()
        });
        test:assertEquals(flagged, ["database"], string `character ${c}`);
    }
}

@test:Config {
    groups: ["connection", "url-syntax"]
}
function testUrlSyntaxWarningForHostDatabaseAndFailoverHosts() {
    string[] flagged = warnOnUrlSyntax({
        host: "localhost:3306/shop?allowMultiQueries=true",
        port: 0,
        user: "root",
        password: (),
        database: "shop?allowMultiQueries=true",
        options: {
            failoverConfig: {
                failoverServers: [
                    {host: "replica-1.example.com", port: 3306},
                    {host: "replica-2.example.com,attacker.example.com", port: 3306}
                ]
            }
        },
        connectionPool: ()
    });
    test:assertEquals(flagged, ["host", "database", "failoverConfig.failoverServers[1].host"]);
}
