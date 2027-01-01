// Copyright (c) 2026 WSO2 LLC. (http://www.wso2.org)
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied.  See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/io;
import ballerinax/mysql;
import ballerinax/mysql as db;

configurable string host = "localhost";
configurable string user = "app";
configurable string password = ?;

const EMPTY_PASSWORD = "";
const SECRET = "s3cr3t";

type Database mysql:Client;

final mysql:Client configuredClient = check new (host, user, password, "examples", 3306);

public function main() returns error? {
    int count = check configuredClient->queryRow(`SELECT COUNT(*) FROM information_schema.tables`);
    io:println(count);
    check greet();

    mysql:Client namedEmpty = check new (host = host, user = user, password = "", database = "examples");
    mysql:Client positionalEmpty = check new (host, user, "", "examples");
    db:Client explicitEmpty = check new db:Client(host, user, password = "");
    mysql:Client|error unhandledEmpty = new ("localhost", "root", "");
    mysql:Client bracedEmpty = check new (host, user, password = (""));
    mysql:Client quotedName = check new (host, user, 'password = "");
    mysql:Client constantEmpty = check new (host, user, EMPTY_PASSWORD);
    mysql:Client templateEmpty = check new (host, user, string ``);
    Database aliasedEmpty = check new (host, user, "");
    mysql:Client castEmpty = check new (host, user, <string>"");
    mysql:Client quotedEscapedName = check new (host, user, 'passw\u{6f}rd = "");
    mysql:Client escapedName = check new (host, user, pass\u{77}ord = "");

    mysql:Client namedConfigured = check new (password = password, user = user, host = host);
    mysql:Client literal = check new (host, user, "s3cr3t", "examples");
    mysql:Client constantSecret = check new (host, user, SECRET);
    mysql:Client templateSecret = check new (host, user, string `${password}`);
    Database aliasedConfigured = check new (host, user, password);
    mysql:Client noPassword = check new (host, user);
    mysql:Client nilPassword = check new (host, user, (), "examples");
    mysql:Client emptyUser = check new (host, "", password);
    mysql:Client emptyDatabase = check new (host, user, password, "");
    mysql:Client defaults = check new ();
}

function greet() returns error? {
    io:println(add(1, 2));
}

function add(int a, int b) returns int => a + b;
