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
import ballerina/time;

string complexQueryDb = "QUERY_COMPLEX_PARAMS_DB";

type SelectTestAlias record {
    int INT_TYPE;
    int LONG_TYPE;
    string FLOAT_TYPE;
    float DOUBLE_TYPE;
    boolean BOOLEAN_TYPE;
    string STRING_TYPE;
};

type ResultSetTestAlias record {
    int INT_TYPE;
    int LONG_TYPE;
    string FLOAT_TYPE;
    float DOUBLE_TYPE;
    boolean BOOLEAN_TYPE;
    string STRING_TYPE;
    int DT2INT_TYPE;
};

type ResultDates record {
    string DATE_TYPE;
    string TIME_TYPE;
    string TIMESTAMP_TYPE;
    string DATETIME_TYPE;
};

type ResultDatesRecord record {
    time:Date DATE_TYPE;
    time:TimeOfDay TIME_TYPE;
    time:Civil TIMESTAMP_TYPE;
    time:Civil DATETIME_TYPE;
};

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testGetPrimitiveTypes() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    stream<record {}, error?> streamData = dbClient->query(
        `SELECT INT_TYPE, LONG_TYPE, FORMAT(FLOAT_TYPE, 2) as FLOAT_TYPE, DOUBLE_TYPE,
         BOOLEAN_TYPE, STRING_TYPE from DataTable WHERE ROW_ID = 1`);
    record {|record {} value;|}? data = check streamData.next();
    check streamData.close();
    record {}? value = data?.value;
    check dbClient.close();

    SelectTestAlias expectedData = {
        INT_TYPE: 1,
        LONG_TYPE: 9223372036854774807,
        FLOAT_TYPE: "123.34",
        DOUBLE_TYPE: 2139095039,
        BOOLEAN_TYPE: true,
        STRING_TYPE: "Hello"
    };
    test:assertEquals(value, expectedData, "Expected data did not match.");

}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testToJson() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    stream<record {}, error?> streamData = dbClient->query(
        `SELECT INT_TYPE, LONG_TYPE, FORMAT(FLOAT_TYPE, 2) as FLOAT_TYPE, DOUBLE_TYPE,
        BOOLEAN_TYPE, STRING_TYPE from DataTable WHERE ROW_ID = 1`);
    record {|record {} value;|}? data = check streamData.next();
    check streamData.close();
    record {}? value = data?.value;
    json retVal = check value.cloneWithType(json);

    SelectTestAlias expectedData = {
        INT_TYPE: 1,
        LONG_TYPE: 9223372036854774807,
        FLOAT_TYPE: "123.34",
        DOUBLE_TYPE: 2139095039,
        BOOLEAN_TYPE: true,
        STRING_TYPE: "Hello"
    };
    json expectedDataJson = check expectedData.cloneWithType(json);
    test:assertEquals(retVal, expectedDataJson, "Expected JSON did not match.");

    check dbClient.close();
}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testToJsonComplexTypes() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    stream<record {}, error?> streamData = dbClient->query(`SELECT BLOB_TYPE as blobType,CLOB_TYPE as clobType,BINARY_TYPE as binaryType from
         ComplexTypes where ROW_ID = 1`);
    record {|record {} value;|}? data = check streamData.next();
    check streamData.close();
    record {}? value = data?.value;
    check dbClient.close();

    var complexStringType = {
        blobType: "wso2 ballerina blob test.".toBytes(),
        clobType: "very long text",
        binaryType: "wso2 ballerina binary test.".toBytes()
    };
    test:assertEquals(value, complexStringType, "Expected record did not match.");
}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testComplexTypesNil() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    stream<record {}, error?> streamData = dbClient->query(`SELECT BLOB_TYPE,CLOB_TYPE,BINARY_TYPE from
         ComplexTypes where ROW_ID = 2`);
    record {|record {} value;|}? data = check streamData.next();
    check streamData.close();
    record {}? value = data?.value;
    check dbClient.close();

    var complexStringType = {
        BLOB_TYPE: (),
        CLOB_TYPE: (),
        BINARY_TYPE: ()
    };
    test:assertEquals(value, complexStringType, "Expected record did not match.");
}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testDateTimeStrings() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    sql:ParameterizedQuery insertQuery = `Insert into DateTimeTypes (ROW_ID, DATE_TYPE, TIME_TYPE, TIMESTAMP_TYPE, DATETIME_TYPE)
                                   values (1,'2017-05-23','14:15:23','2017-01-25 16:33:55','2017-01-25 22:33:55')`;
    _ = check dbClient->execute(insertQuery);
    stream<ResultDates, error?> queryResult = dbClient->query(`SELECT DATE_TYPE, TIME_TYPE, TIMESTAMP_TYPE, DATETIME_TYPE
        from DateTimeTypes where ROW_ID = 1`);
    record {|ResultDates value;|}? data = check queryResult.next();
    record {}? value = data?.value;
    check dbClient.close();

    string dateType = "2017-05-23";
    string timeTypeString = "14:15:23";
    string insertedTimeString = "2017-01-25 16:33:55.0";
    string insertedDateTimeString = "2017-01-25 22:33:55.0";

    ResultDates expected = {
        DATE_TYPE: dateType,
        TIME_TYPE: timeTypeString,
        TIMESTAMP_TYPE: insertedTimeString,
        DATETIME_TYPE: insertedDateTimeString
    };
    test:assertEquals(value, expected, "Expected record did not match.");
}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testDateTimeRecords() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    sql:ParameterizedQuery insertQuery = `Insert into DateTimeTypes (ROW_ID, DATE_TYPE, TIME_TYPE, TIMESTAMP_TYPE, DATETIME_TYPE)
         values (2,'2017-05-23','14:15:23','2017-01-25 16:33:55','2017-01-25 22:33:55')`;
    _ = check dbClient->execute(insertQuery);
    stream<ResultDatesRecord, error?> queryResult = dbClient->query(`SELECT DATE_TYPE, TIME_TYPE, TIMESTAMP_TYPE, DATETIME_TYPE
        from DateTimeTypes where ROW_ID = 2`);
    record {|ResultDatesRecord value;|}? data = check queryResult.next();
    record {}? value = data?.value;
    check dbClient.close();

    time:Date dateRecord = {"year": 2017, "month": 5, "day": 23};
    time:TimeOfDay timeRecord = {"hour": 14, "minute": 15, "second": 23};
    time:Civil timestampRecord = {"year": 2017, "month": 1, "day": 25, "hour": 16, "minute": 33, "second": 55};
    time:Civil dateTimeRecord = {"year": 2017, "month": 1, "day": 25, "hour": 22, "minute": 33, "second": 55};

    ResultDatesRecord expected = {
        DATE_TYPE: dateRecord,
        TIME_TYPE: timeRecord,
        TIMESTAMP_TYPE: timestampRecord,
        DATETIME_TYPE: dateTimeRecord
    };
    test:assertEquals(value, expected, "Expected record did not match.");
}

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testColumnAlias() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    stream<ResultSetTestAlias, error?> queryResult = dbClient->query(`SELECT dt1.INT_TYPE, dt1.LONG_TYPE, FORMAT(dt1.FLOAT_TYPE, 2) as FLOAT_TYPE,
           dt1.DOUBLE_TYPE,dt1.BOOLEAN_TYPE, dt1.STRING_TYPE,dt2.INT_TYPE as dt2INT_TYPE from DataTable dt1
           left join DataTableRep dt2 on dt1.ROW_ID = dt2.ROW_ID WHERE dt1.ROW_ID = 1`);

    ResultSetTestAlias expectedData = {
        INT_TYPE: 1,
        LONG_TYPE: 9223372036854774807,
        FLOAT_TYPE: "123.34",
        DOUBLE_TYPE: 2139095039,
        BOOLEAN_TYPE: true,
        STRING_TYPE: "Hello",
        DT2INT_TYPE: 100
    };
    int counter = 0;
    check from ResultSetTestAlias value in queryResult
        do {
            test:assertEquals(value, expectedData, "Expected record did not match.");
            counter = counter + 1;
        };
    test:assertEquals(counter, 1, "Expected only one data row.");
    check dbClient.close();
}

type ResultTimestampTuple record {
    [int, decimal] TIMESTAMP_TYPE;
    time:Utc DATETIME_TYPE;
};

@test:Config {
    groups: ["query", "query-complex-params"]
}
function testTimestampIntoTuple() returns error? {
    Client dbClient = check new (host, user, password, complexQueryDb, port);
    _ = check dbClient->execute(`Insert into DateTimeTypes (ROW_ID, DATE_TYPE, TIME_TYPE, TIMESTAMP_TYPE, DATETIME_TYPE)
         values (3,'2017-05-23','14:15:23','2017-01-25 16:33:55','2017-01-25 16:33:55')`);
    ResultTimestampTuple result = check dbClient->queryRow(
        `SELECT TIMESTAMP_TYPE, DATETIME_TYPE from DateTimeTypes where ROW_ID = 3`);
    [int, decimal] tupleValue = check dbClient->queryRow(
        `SELECT TIMESTAMP_TYPE from DateTimeTypes where ROW_ID = 3`);
    check dbClient.close();
    test:assertEquals(result.TIMESTAMP_TYPE, result.DATETIME_TYPE);
    test:assertEquals(tupleValue, result.DATETIME_TYPE);
}
