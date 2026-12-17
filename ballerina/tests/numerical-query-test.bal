// Copyright (c) 2020, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
//
// WSO2 Inc. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/sql;
import ballerina/test;

string database = "QUERY_NUMERIC_PARAMS_DB";

type NumericTypeForQuery record {
    int id;
    int int_type;
    int bigint_type;
    int smallint_type;
    int tinyint_type;
    boolean bit_type;
    decimal decimal_type;
    decimal numeric_type;
    float float_type;
    float real_type;
};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQuery() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<record {}, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {}? returnData = ();
    check from record{} data in streamData
        do {
            returnData = data;
        };
    check dbClient.close();

    if !(returnData is ()) {
        test:assertEquals(returnData["ID"], 1);
        test:assertEquals(returnData["INT_TYPE"], 2147483647);
        test:assertEquals(returnData["BIGINT_TYPE"], 9223372036854774807);
        test:assertEquals(returnData["SMALLINT_TYPE"], 32767);
        test:assertEquals(returnData["TINYINT_TYPE"], 127);
        test:assertEquals(returnData["BIT_TYPE"], true);
        test:assertEquals(returnData["REAL_TYPE"], 1234.567);
        test:assertTrue(returnData["DECIMAL_TYPE"] is decimal);
        test:assertTrue(returnData["NUMERIC_TYPE"] is decimal);
        test:assertTrue(returnData["FLOAT_TYPE"] is float);
    } else {
        test:assertFail("Return data is nil.");
    }

}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericTypeRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericTypeForQuery, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    NumericTypeForQuery? returnData = ();
    check from NumericTypeForQuery data in streamData
        do {
            returnData = data;
        };
    check dbClient.close();

    test:assertEquals(returnData?.id, 1);
    test:assertEquals(returnData?.int_type, 2147483647);
    test:assertEquals(returnData?.bigint_type, 9223372036854774807);
    test:assertEquals(returnData?.smallint_type, 32767);
    test:assertEquals(returnData?.tinyint_type, 127);
    test:assertEquals(returnData?.bit_type, true);
    test:assertEquals(returnData?.real_type, 1234.567);
    test:assertTrue(returnData?.decimal_type is decimal);
    test:assertTrue(returnData?.numeric_type is decimal);
    test:assertTrue(returnData?.float_type is float);
}

type NumericInvalidColumn record {|
    int num_id;
    int int_type;
    int bigint_type;
    int smallint_type;
    int tinyint_type;
    boolean bit_type;
    decimal decimal_type;
    decimal numeric_type;
    float float_type;
    float real_type;
|};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericInvalidColumnRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericInvalidColumn, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {|NumericInvalidColumn value;|}|sql:Error? data = streamData.next();
    check streamData.close();
    check dbClient.close();
    test:assertTrue(data is error);
    error dbError = <error>data;
    test:assertEquals(dbError.message(), "No mapping field found for SQL table column 'ID' in the record type 'NumericInvalidColumn'", "Error message differs");
}

type NumericOptionalType record {
    int? id;
    int? int_type;
    int? bigint_type;
    int? smallint_type;
    int? tinyint_type;
    boolean? bit_type;
    decimal? decimal_type;
    decimal? numeric_type;
    float? float_type;
    float? real_type;
};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericOptionalTypeRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericOptionalType, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {|NumericOptionalType value;|}? data = check streamData.next();
    check streamData.close();
    NumericOptionalType? returnData = data?.value;
    check dbClient.close();

    test:assertEquals(returnData?.id, 1);
    test:assertEquals(returnData?.int_type, 2147483647);
    test:assertEquals(returnData?.bigint_type, 9223372036854774807);
    test:assertEquals(returnData?.smallint_type, 32767);
    test:assertEquals(returnData?.tinyint_type, 127);
    test:assertEquals(returnData?.bit_type, true);
    test:assertEquals(returnData?.real_type, 1234.567);
    test:assertTrue(returnData?.decimal_type is decimal);
    test:assertTrue(returnData?.numeric_type is decimal);
    test:assertTrue(returnData?.float_type is float);
}

type NumericUnionType record {
    int|string id;
    int|string int_type;
    int|string bigint_type;
    int|string smallint_type;
    int|string tinyint_type;
    boolean|string bit_type;
    int|decimal decimal_type;
    decimal|int numeric_type;
    decimal|float? float_type;
    decimal|float? real_type;
};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericUnionTypeRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericUnionType, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {|NumericUnionType value;|}? data = check streamData.next();
    check streamData.close();
    NumericUnionType? returnData = data?.value;
    check dbClient.close();

    test:assertEquals(returnData?.id, 1);
    test:assertEquals(returnData?.int_type, 2147483647);
    test:assertEquals(returnData?.bigint_type, 9223372036854774807);
    test:assertEquals(returnData?.smallint_type, 32767);
    test:assertEquals(returnData?.tinyint_type, 127);
    test:assertEquals(returnData?.bit_type, true);
    test:assertEquals(returnData?.real_type, 1234.567);
    test:assertTrue(returnData?.decimal_type is decimal);
    test:assertTrue(returnData?.numeric_type is decimal);
    test:assertTrue(returnData?.float_type is float);

}

type NumericStringType record {
    string? id;
    string? int_type;
    string? bigint_type;
    string? smallint_type;
    string? tinyint_type;
    string? bit_type;
    string? decimal_type;
    string? numeric_type;
    string? float_type;
    string? real_type;
};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericStringTypeRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericStringType, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {|NumericStringType value;|}? data = check streamData.next();
    check streamData.close();
    NumericStringType? returnData = data?.value;
    check dbClient.close();

    test:assertEquals(returnData?.id, "1");
    test:assertEquals(returnData?.int_type, "2147483647");
    test:assertEquals(returnData?.bigint_type, "9223372036854774807");
    test:assertEquals(returnData?.smallint_type, "32767");
    test:assertEquals(returnData?.tinyint_type, "127");
    test:assertEquals(returnData?.bit_type, "true");
    test:assertEquals(returnData?.real_type, "1234.567");
    test:assertFalse(returnData?.decimal_type is ());
    test:assertFalse(returnData?.numeric_type is ());
    test:assertFalse(returnData?.float_type is ());
}

public type CustomType int|decimal|float|boolean;

type NumericCustomType record {
    CustomType id;
    CustomType int_type;
    CustomType bigint_type;
    CustomType smallint_type;
    CustomType tinyint_type;
    CustomType bit_type;
    CustomType decimal_type;
    CustomType numeric_type;
    CustomType float_type;
    CustomType real_type;
};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryNumericCustomTypeRecord() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<NumericCustomType, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericTypes`);
    record {|NumericCustomType value;|}? data = check streamData.next();
    check streamData.close();
    NumericCustomType? returnData = data?.value;
    check dbClient.close();

    test:assertEquals(returnData?.id, 1);
    test:assertEquals(returnData?.int_type, 2147483647);
    test:assertEquals(returnData?.bigint_type, 9223372036854774807);
    test:assertEquals(returnData?.smallint_type, 32767);
    test:assertEquals(returnData?.tinyint_type, 127);
    test:assertEquals(returnData?.bit_type, 1);
    test:assertEquals(returnData?.real_type, 1234.567);
    test:assertTrue(returnData?.decimal_type is decimal);
    test:assertTrue(returnData?.numeric_type is decimal);
    test:assertTrue(returnData?.float_type is float);

}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testQueryFromNullTable() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    stream<record {}, sql:Error?> streamData = dbClient->query(`SELECT * FROM NumericNullTypes`);
    record {} returnData = {};
    int count = 0;
    check from record{} data in streamData
        do {
            returnData = data;
            count += 1;
        };
    check dbClient.close();
    test:assertEquals(count, 2, "More than one record present");
    test:assertEquals(returnData["ID"], 2);
    test:assertEquals(returnData["INT_TYPE"], ());
    test:assertEquals(returnData["BIGINT_TYPE"], ());
    test:assertEquals(returnData["SMALLINT_TYPE"], ());
    test:assertEquals(returnData["TINYINT_TYPE"], ());
    test:assertEquals(returnData["BIT_TYPE"], ());
    test:assertEquals(returnData["DECIMAL_TYPE"], ());
    test:assertEquals(returnData["NUMERIC_TYPE"], ());
    test:assertEquals(returnData["REAL_TYPE"], ());
}

type OpenRow record {};

type BigIntUnsignedString record {|
    int id;
    string? bigint_unsigned_type;
|};

type BitAsInt record {|
    int id;
    int? bit8_type;
    int? bit12_type;
    int? bool_type;
|};

type BitAsString record {|
    int id;
    string? bit8_type;
    string? bit12_type;
|};

type BitAsBoolean record {|
    int id;
    boolean? bit8_type;
    boolean? bit12_type;
    boolean? bool_type;
|};

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testBigIntUnsignedIntoString() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    string maxValue = check dbClient->queryRow(
        `SELECT BIGINT_UNSIGNED_TYPE FROM UnsignedAndBitTypes WHERE ID = 1`);
    BigIntUnsignedString[] rows = check from BigIntUnsignedString row in dbClient->query(
        `SELECT ID, BIGINT_UNSIGNED_TYPE FROM UnsignedAndBitTypes ORDER BY ID`, BigIntUnsignedString) select row;
    check dbClient.close();
    test:assertEquals(maxValue, "18446744073709551615");
    test:assertEquals(rows, [
        {id: 1, bigint_unsigned_type: "18446744073709551615"},
        {id: 2, bigint_unsigned_type: ()},
        {id: 3, bigint_unsigned_type: "42"}
    ]);
}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testBigIntUnsignedIntoInt() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    int smallValue = check dbClient->queryRow(`SELECT BIGINT_UNSIGNED_TYPE FROM UnsignedAndBitTypes WHERE ID = 3`);
    int|sql:Error maxValue = dbClient->queryRow(`SELECT BIGINT_UNSIGNED_TYPE FROM UnsignedAndBitTypes WHERE ID = 1`);
    check dbClient.close();
    test:assertEquals(smallValue, 42);
    test:assertTrue(maxValue is sql:DatabaseError, "Expected sql:DatabaseError for a value above the int range.");
}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testBitColumnsIntoInt() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    BitAsInt[] rows = check from BitAsInt row in dbClient->query(
        `SELECT ID, BIT8_TYPE, BIT12_TYPE, BOOL_TYPE FROM UnsignedAndBitTypes ORDER BY ID`, BitAsInt) select row;
    int bit8 = check dbClient->queryRow(`SELECT BIT8_TYPE FROM UnsignedAndBitTypes WHERE ID = 1`);
    check dbClient.close();
    test:assertEquals(rows, [
        {id: 1, bit8_type: 5, bit12_type: 2561, bool_type: 1},
        {id: 2, bit8_type: (), bit12_type: (), bool_type: ()},
        {id: 3, bit8_type: 0, bit12_type: 0, bool_type: 0}
    ]);
    test:assertEquals(bit8, 5);
}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testBitColumnsIntoString() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    BitAsString[] rows = check from BitAsString row in dbClient->query(
        `SELECT ID, BIT8_TYPE, BIT12_TYPE FROM UnsignedAndBitTypes ORDER BY ID`, BitAsString) select row;
    string bit12 = check dbClient->queryRow(`SELECT BIT12_TYPE FROM UnsignedAndBitTypes WHERE ID = 1`);
    check dbClient.close();
    test:assertEquals(rows, [
        {id: 1, bit8_type: "00000101", bit12_type: "101000000001"},
        {id: 2, bit8_type: (), bit12_type: ()},
        {id: 3, bit8_type: "00000000", bit12_type: "000000000000"}
    ]);
    test:assertEquals(bit12, "101000000001");
}

@test:Config {
    groups: ["query", "query-numeric-params"]
}
function testBitColumnsIntoBoolean() returns error? {
    Client dbClient = check new (host, user, password, database, port);
    BitAsBoolean[] rows = check from BitAsBoolean row in dbClient->query(
        `SELECT ID, BIT8_TYPE, BIT12_TYPE, BOOL_TYPE FROM UnsignedAndBitTypes ORDER BY ID`, BitAsBoolean) select row;
    record {}[] openRows = check from record {} row in dbClient->query(
        `SELECT BIT8_TYPE, BIT12_TYPE FROM UnsignedAndBitTypes WHERE ID = 1`, OpenRow) select row;
    check dbClient.close();
    test:assertEquals(rows, [
        {id: 1, bit8_type: true, bit12_type: true, bool_type: true},
        {id: 2, bit8_type: (), bit12_type: (), bool_type: ()},
        {id: 3, bit8_type: false, bit12_type: false, bool_type: false}
    ]);
    test:assertEquals(openRows, [{BIT8_TYPE: true, BIT12_TYPE: true}]);
}
